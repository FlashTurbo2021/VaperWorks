package com.createfly.vaporworks;
import java.util.*;
import java.nio.file.Files;
import com.mojang.authlib.GameProfile;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
final class PhoneLootboxVerification {
    private static int checks;
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);checks++;}
    static int run(MinecraftServer server)throws Exception{
        Class<?> economy;
        try{economy=Class.forName("net.kpkh_buyer.economy.EconomyManager");}catch(ClassNotFoundException e){throw new AssertionError("Lootbox verification needs real Buyer API",e);}
        economy.getMethod("initialize",java.nio.file.Path.class).invoke(null,Files.createTempDirectory("vaporworks-lootbox-buyer-"));
        BuyerEconomy.connect(PhoneLootboxVerification.class.getClassLoader());
        try{
            var p=new ServerPlayer(server,server.overworld(),new GameProfile(UUID.randomUUID(),"LootboxTest"),ClientInformation.createDefault()){
                @Override public void sendOverlayMessage(net.minecraft.network.chat.Component message){}
            };
            int price=PhoneEconomyConfig.phoneLootboxPrice,casePrice=PhoneEconomyConfig.caseLootboxPrice;
            economy.getMethod("setBalance",UUID.class,double.class).invoke(null,p.getUUID(),price+casePrice+100.0);
            String result=PhoneLootboxes.purchase(p,"phone");
            check(result.startsWith("loot:"),"Paid phone lootbox awards a real registered phone");
            check(BuyerEconomy.balance(p.getUUID())==casePrice+100.0,"Phone price withdrawn from real Buyer balance exactly once");
            check(p.getInventory().getItem(0).isEmpty(),"Reward is not delivered before animation");
            PhoneLootboxes.deliver(p,System.currentTimeMillis());check(p.getInventory().getItem(0).isEmpty(),"Early claim cannot skip animation");
            check(!PhoneLootboxes.purchase(p,"phone").startsWith("loot:"),"Duplicate opening rejected while reward pending");
            PhoneLootboxes.deliver(p,System.currentTimeMillis()+PhoneLootboxes.OPEN_MILLIS+1);
            var reward=p.getInventory().getItem(0);check(PhoneLootboxes.phones().contains(reward.getItem()),"Reward belongs to four-model pool");
            check(PhoneItem.charge(reward)==PhoneItem.CAPACITY,"Reward phone arrives charged");
            result=PhoneLootboxes.purchase(p,"case");check(result.startsWith("loot:phone_case_"),"Case pool awards a case item");
            check(BuyerEconomy.balance(p.getUUID())==100.0,"Case price also uses Buyer currency");
            PhoneLootboxes.deliver(p,System.currentTimeMillis()+PhoneLootboxes.OPEN_MILLIS+1);
            check(!PhoneLootboxes.purchase(p,"phone").startsWith("loot:"),"Insufficient balance cannot award phone");
            check(!PhoneLootboxes.purchase(p,"invalid").startsWith("loot:"),"Forged kind rejected");
            check(BuyerEconomy.balance(p.getUUID())==100.0,"Rejected purchases cannot debit balance");
            p.setItemInHand(InteractionHand.OFF_HAND,reward.copy());p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Vaporworks.CASE_RED,2));
            String model=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(reward.getItem()).getPath();
            net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,p.getMainHandItem(),tag->tag.putString("case_model","incompatible_model"));
            Vaporworks.CASE_RED.use(server.overworld(),p,InteractionHand.MAIN_HAND);
            check(p.getMainHandItem().getCount()==2,"Incompatible case is not consumed");
            net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,p.getMainHandItem(),tag->tag.putString("case_model",model));
            int bodyColor=PhoneItem.color(p.getOffhandItem());
            Vaporworks.CASE_RED.use(server.overworld(),p,InteractionHand.MAIN_HAND);
            check(PhoneItem.color(p.getOffhandItem())==bodyColor,"Case preserves phone body color");
            check(PhoneItem.phoneCase(p.getOffhandItem()).is(Vaporworks.CASE_RED),"Separate physical case is installed");
            var saved=PhoneItem.phoneCase(p.getOffhandItem());PhoneItem.phoneCase(p.getOffhandItem(),ItemStack.EMPTY);
            check(PhoneItem.phoneCase(p.getOffhandItem()).isEmpty()&&PhoneItem.color(p.getOffhandItem())==bodyColor,"Removing case preserves body color");
            check(saved.getCount()==1,"Removed case returns exactly one physical item");
            check(p.getMainHandItem().getCount()==1,"Installing a case consumes exactly one");
            for(int i=0;i<36;i++)p.getInventory().setItem(i,new ItemStack(Items.STONE,64));
            economy.getMethod("setBalance",UUID.class,double.class).invoke(null,p.getUUID(),price+100.0);
            check(!PhoneLootboxes.purchase(p,"phone").startsWith("loot:"),"Full inventory rejects before charging");
            check(BuyerEconomy.balance(p.getUUID())==price+100.0,"Full inventory preserves Buyer money");
            check(PhoneLootboxes.phones().stream().distinct().count()==4&&PhoneLootboxes.cases().stream().distinct().count()==7,"Pools contain distinct registered rewards");
            var counts=new java.util.HashMap<Item,Integer>();
            for(int roll=0;roll<600;roll++)counts.merge(PhoneLootboxes.caseReward(roll),1,Integer::sum);
            check(counts.get(Vaporworks.CASE_LEGENDARY)==6,"Legendary probability is exactly one percent");
            for(var item:PhoneLootboxes.cases())if(item!=Vaporworks.CASE_LEGENDARY)check(counts.get(item)==99,"Ordinary colors each retain equal 16.5 percent chance");
            var legend=new ItemStack(Vaporworks.CASE_LEGENDARY);PhoneCaseItem.model(legend,"google_pixel_10");
            check(legend.hasFoil(),"Legendary reward has visible foil");
            p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Vaporworks.PIXEL_PHONE));p.setItemInHand(InteractionHand.MAIN_HAND,legend);
            Vaporworks.CASE_LEGENDARY.use(server.overworld(),p,InteractionHand.MAIN_HAND);
            var installed=PhoneItem.phoneCase(p.getOffhandItem());
            check(installed.is(Vaporworks.CASE_LEGENDARY)&&installed.hasFoil()&&PhoneCaseItem.model(installed).equals("google_pixel_10"),"Installed legendary preserves identity, foil and model");
            System.out.println("PHONE_LOOTBOX_OK: "+checks+" checks passed");return checks;
        }finally{economy.getMethod("shutdown").invoke(null);}
    }
}
