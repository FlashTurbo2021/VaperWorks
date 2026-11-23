package com.createfly.vaporworks;

import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import java.util.*;

final class PhoneVerification {
    private static int checks;
    private static long clock=System.currentTimeMillis();
    private static void check(boolean ok,String message) {if(!ok)throw new AssertionError(message);checks++;}
    private static PhoneData.Account account(ServerPlayer p) {return PhoneService.accounts(p).get(p.getUUID().toString());}
    private static void act(ServerPlayer p,String action,String target,String text,int value) {
        clock+=2000; PhoneService.handle(p,new PhonePayload.Action(action,target,text,value),clock);
    }
    static int run(MinecraftServer server) {
        ServerPlayer alice=new ServerPlayer(server,server.overworld(),new GameProfile(UUID.randomUUID(),"PhoneAlice"),ClientInformation.createDefault());
        ServerPlayer bob=new ServerPlayer(server,server.overworld(),new GameProfile(UUID.randomUUID(),"PhoneBob"),ClientInformation.createDefault());
        alice.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Vaporworks.BIG_SAMSUNG_PHONE));
        bob.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Vaporworks.BIG_SAMSUNG_PHONE));
        ((PhoneItem)Vaporworks.BIG_SAMSUNG_PHONE).setStoredEnergy(alice.getMainHandItem(),PhoneItem.CAPACITY);
        ((PhoneItem)Vaporworks.BIG_SAMSUNG_PHONE).setStoredEnergy(bob.getOffhandItem(),PhoneItem.CAPACITY);
        PhoneService.open(alice); PhoneService.open(bob);
        check(account(alice).coins()==500,"Initial credit");
        PhoneService.open(alice);check(account(alice).coins()==500,"Opening another phone cannot create coins");
        act(alice,"daily","","",0);check(account(alice).coins()==700,"Daily bonus");
        act(alice,"daily","","",0);check(account(alice).coins()==700,"Repeated daily claim rejected");
        check(PhoneService.OFFERS.isEmpty(),"Phone store no longer offers physical items");
        act(alice,"buy","coil","",0);check(account(alice).coins()==700,"Removed item purchase cannot spend casino coins");
        act(alice,"message",bob.getUUID().toString(),"Привет, это Макс!",0);
        check(account(bob).messages().size()==1,"Offline recipient receives persistent message");
        check(account(alice).messages().size()==1,"Outgoing message saved");
        check(account(bob).messages().getFirst().from().equals(alice.getUUID().toString()),"Sender authenticated on server");
        act(alice,"message",bob.getUUID().toString(),"bad\ntext",0);
        check(account(bob).messages().size()==1,"Control characters rejected");
        act(alice,"message",bob.getUUID().toString(),"bad§ctext",0);
        check(account(bob).messages().size()==1,"Formatting injection rejected");
        act(alice,"spin","","",-10);check(account(alice).coins()==700,"Invalid bet rejected");
        act(alice,"spin","","",10);
        int coins=account(alice).coins();check(coins>=690 && coins<=890,"Slot transaction within payout bounds");
        PhoneService.handle(alice,new PhonePayload.Action("spin","","",10),clock+200);
        check(account(alice).coins()==coins,"Server enforces spin cooldown");
        alice.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        act(alice,"buy","coil","",0);check(account(alice).coins()==coins,"No transactions without phone");
        for(var offer:PhoneService.OFFERS) {
            var item=net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(offer.item()));
            check(item!=null && item!=net.minecraft.world.item.Items.AIR,"Store item exists: "+offer.item());
            check(offer.count()<=new ItemStack(item).getMaxStackSize(),"Store quantity valid");
        }
        clock+=2000;
        PhoneService.handle(bob,new PhonePayload.Action("sync","","",0),clock);
        PhoneService.handle(bob,new PhonePayload.Action("paint","","",0x00AAFF),++clock);
        check(account(bob).coins()==400,"Background sync must not swallow a payment one millisecond later");
        check(PhoneItem.color(bob.getOffhandItem())==0x00AAFF,"Paint updates actual held phone");
        act(bob,"paint","","",0x00AAFF);
        check(account(bob).coins()==400,"Duplicate paint does not charge");
        act(bob,"paint","","",-1);
        check(account(bob).coins()==400 && PhoneItem.color(bob.getOffhandItem())==0x00AAFF,"Invalid RGB does not charge or recolor");
        for(int rgb=1;rgb<=4;rgb++)act(bob,"paint","","",rgb);
        check(account(bob).coins()==0,"Repeated different paint charges exact casino price");
        act(bob,"paint","","",5);
        check(account(bob).coins()==0 && PhoneItem.color(bob.getOffhandItem())==4,"Insufficient casino coins rejects paint");
        var original=account(bob);
        var encoded=PhoneData.ACCOUNT_CODEC.encodeStart(JsonOps.INSTANCE,original).getOrThrow();
        check(PhoneData.ACCOUNT_CODEC.parse(JsonOps.INSTANCE,encoded).getOrThrow().equals(original),"Persistent account round trip");
        var bounded=original;
        for(int i=0;i<80;i++) bounded=bounded.append(new PhoneData.Message("a","A","b","B",""+i,clock));
        check(bounded.messages().size()==original.messages().size()+80 && bounded.messages().getLast().body().equals("79"),"History is retained without the old 60 message cap");
        for(int a=0;a<6;a++)for(int b=0;b<6;b++)for(int c=0;c<6;c++) {
            int payout=PhoneData.payout(a,b,c,100);
            check(payout>=0 && payout<=2000,"Bounded payout");
        }
        RegistryFriendlyByteBuf buffer=new RegistryFriendlyByteBuf(Unpooled.buffer(),server.registryAccess());
        try {
            var action=new PhonePayload.Action("message",bob.getUUID().toString(),"Привет",10);
            PhonePayload.Action.CODEC.encode(buffer,action);check(PhonePayload.Action.CODEC.decode(buffer).equals(action),"Action packet round trip");
            var snapshot=new PhoneData.Snapshot(true,alice.getUUID().toString(),coins,0,List.of(),original.messages(),PhoneService.OFFERS,"ОК",1,2,3,42,-1,1000,0,false,PhoneItem.CAPACITY,0x8FA9B8,100,100,false,0,0,0,1440);
            PhonePayload.State.CODEC.encode(buffer,new PhonePayload.State(snapshot));
            check(PhonePayload.State.CODEC.decode(buffer).snapshot().equals(snapshot),"Private snapshot packet round trip");
        } finally {buffer.release();}
        for(boolean dailyFirst:new boolean[]{true,false}){
            var gambler=new ServerPlayer(server,server.overworld(),new GameProfile(UUID.randomUUID(),"CasinoTest"),ClientInformation.createDefault());
            gambler.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Vaporworks.BIG_SAMSUNG_PHONE));
            ((PhoneItem)gambler.getMainHandItem().getItem()).setStoredEnergy(gambler.getMainHandItem(),PhoneItem.CAPACITY);PhoneService.open(gambler);
            long seed=0;int aa,bb,cc;while(true){var rng=net.minecraft.util.RandomSource.create(seed);aa=rng.nextInt(6);bb=rng.nextInt(6);cc=rng.nextInt(6);if(aa==bb&&bb==cc)break;seed++;}
            gambler.getRandom().setSeed(seed);clock+=10000;long t=clock;
            PhoneService.handle(gambler,new PhonePayload.Action(dailyFirst?"daily":"spin","","",10),t);
            PhoneService.handle(gambler,new PhonePayload.Action(dailyFirst?"spin":"daily","","",10),t+1);
            int expected=500+200-10+PhoneData.payout(aa,bb,cc,10);
            check(account(gambler).coins()==expected,"Bonus and winning spin 1ms apart settle exactly once, dailyFirst="+dailyFirst);
            PhoneService.handle(gambler,new PhonePayload.Action("daily","","",0),t+2);
            PhoneService.handle(gambler,new PhonePayload.Action("spin","","",10),t+3);
            check(account(gambler).coins()==expected,"Repeated bonus and spin cannot double settle");
            gambler.getRandom().setSeed(seed);PhoneService.handle(gambler,new PhonePayload.Action("spin","","",10),t+1802);
            check(account(gambler).coins()==expected-10+PhoneData.payout(aa,bb,cc,10),"Next eligible winning spin credited exactly");
            PhoneBoot.brick(gambler.getMainHandItem());check(PhoneBoot.bricked(gambler.getMainHandItem().copy()),"Bricked state persists in physical item");
            PhoneService.handle(gambler,new PhonePayload.Action("spin","","",10),t+4000);
            check(account(gambler).coins()==expected-10+PhoneData.payout(aa,bb,cc,10),"Bricked phone cannot operate applications");
        }
        for(var model:List.of(Vaporworks.BIG_SAMSUNG_PHONE,Vaporworks.XIAOMI_PHONE,Vaporworks.ONEPLUS_PHONE,Vaporworks.PIXEL_PHONE,Vaporworks.IPHONE_PHONE)){
            String modelId=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(model).getPath();
            for(var color:PhoneLootboxes.cases()){
                var cover=new ItemStack(color);PhoneCaseItem.model(cover,modelId);
                check(PhoneCaseItem.model(cover.copy()).equals(modelId),"Case model persists for every color/model");
                check(cover.getHoverName().getString().contains(PhoneCaseItem.modelName(modelId)),"Case name identifies actual phone model");
                check(cover.get(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA).strings().getFirst().equals(modelId),"Case render model matches compatibility model");
            }
        }
        var unboundCover=new ItemStack(Vaporworks.CASE_BLUE);
        check(PhoneCaseItem.model(unboundCover).isEmpty()&&!unboundCover.getHoverName().getString().contains("67"),"Unbound case no longer mislabeled as Samsung");
        return checks;
    }
}
