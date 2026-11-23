package com.createfly.vaporworks;

import com.mojang.authlib.GameProfile;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.*;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import team.reborn.energy.api.EnergyStorage;
import java.util.*;

final class VaporCareVerification {
    private static int checks;
    private static void check(boolean ok,String reason){if(!ok)throw new AssertionError(reason);checks++;}
    private static CompoundTag data(ItemStack s){return s.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();}
    private static void clearTower(ServerLevel level,BlockPos base){
        level.setBlockAndUpdate(base,Blocks.AIR.defaultBlockState());
        for(var part:CellTowerContent.structure()){
            var pos=base.offset(part.offset());level.getChunk(pos.getX()>>4,pos.getZ()>>4);
            level.setBlockAndUpdate(pos,Blocks.AIR.defaultBlockState());
        }
        CellularNetwork.clear();
    }
    private static void buildTower(ServerLevel level,BlockPos base){
        level.setBlockAndUpdate(base,CellTowerContent.BLOCK.defaultBlockState());
        for(var part:CellTowerContent.structure()){
            var pos=base.offset(part.offset());level.getChunk(pos.getX()>>4,pos.getZ()>>4);
            level.setBlockAndUpdate(pos,part.block().defaultBlockState());
        }
    }
    private static ItemStack bottle(int strength,int ml){return new ItemStack(Vaporworks.STRENGTH_JUICES.get("berry_juice_"+strength+"mg_"+ml+"ml"));}
    static int run(MinecraftServer server){
        ServerLevel level=server.overworld();
        var player=new ServerPlayer(server,level,new GameProfile(UUID.randomUUID(),"VaporCareTest"),ClientInformation.createDefault()){
            @Override public void sendSystemMessage(net.minecraft.network.chat.Component message){}
            @Override public void sendOverlayMessage(net.minecraft.network.chat.Component message){}
        };
        player.connection=new net.minecraft.server.network.ServerGamePacketListenerImpl(server,new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND),player,net.minecraft.server.network.CommonListenerCookie.createInitial(player.getGameProfile(),false)){
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet){}
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet,io.netty.channel.ChannelFutureListener listener){}
        };
        RespiratoryState.puff(player,20,50,160);
        check(!player.hasEffect(MobEffects.NAUSEA),"First short puff never triggers frequent-puff penalty even at maximum strength/power");
        check(SmokeHealth.strain(0,0,0,120,50,Integer.MAX_VALUE)<36,"One puff cannot reach frequent-puff threshold regardless of NBT watts");
        for(int bars=0;bars<=4;bars++){
            check(CellularNetwork.bytesPerTick(bars)>=0,"Signal rate is nonnegative");
            if(bars>0)check(CellularNetwork.bytesPerTick(bars)>CellularNetwork.bytesPerTick(bars-1),"Each signal bar increases transfer speed");
        }
        check(CellularNetwork.towerBars(0,false)==4&&CellularNetwork.towerBars(200,false)==3&&CellularNetwork.towerBars(350,false)==2&&CellularNetwork.towerBars(500,false)==1&&CellularNetwork.towerBars(513,false)==0,"Tower coverage falls with distance and ends at 512 blocks");
        check(CellularNetwork.towerBars(30,true)==3,"Underground coverage attenuates by one bar");
        int previous=-1;
        for(int bars=0;bars<=4;bars++){int delivered=0;for(int frame=0;frame<1000;frame++)if(CellularNetwork.transmit(bars,frame))delivered++;check(delivered>previous,"Stronger signal delivers more call audio packets");previous=delivered;}
        var towerPos=new BlockPos(0,80,0);level.getChunk(0,0);clearTower(level,towerPos);player.setPos(.5,80,.5);CellularNetwork.forget(player.getUUID());
        check(CellularNetwork.bars(player)==2,"Surface without tower retains weak basic coverage");
        level.setBlockAndUpdate(towerPos,CellTowerContent.BLOCK.defaultBlockState());CellularNetwork.register(level,towerPos);CellularNetwork.forget(player.getUUID());
        check(CellularNetwork.bars(player)==2,"Standalone controller cannot amplify signal");
        buildTower(level,towerPos);CellularNetwork.register(level,towerPos);CellularNetwork.forget(player.getUUID());
        check(CellularNetwork.bars(player)==4,"Placed tower strengthens actual player signal");
        level.setBlockAndUpdate(towerPos.above(3),Blocks.AIR.defaultBlockState());CellularNetwork.forget(player.getUUID());
        check(CellularNetwork.bars(player)==2,"Breaking mast disables multiblock coverage");
        buildTower(level,towerPos);CellularNetwork.register(level,towerPos);CellularNetwork.forget(player.getUUID());
        check(CellularNetwork.bars(player)==4,"Repairing mast restores coverage");
        level.setBlockAndUpdate(towerPos.offset(1,0,1),Blocks.AIR.defaultBlockState());CellularNetwork.forget(player.getUUID());
        check(CellularNetwork.bars(player)==2,"Incomplete foundation disables coverage");
        buildTower(level,towerPos);CellularNetwork.register(level,towerPos);CellularNetwork.forget(player.getUUID());

        level.setBlockAndUpdate(towerPos,Blocks.AIR.defaultBlockState());CellularNetwork.forget(player.getUUID());
        check(CellularNetwork.bars(player)==2,"Breaking tower removes its coverage");
        var demoPhone=new ItemStack(Vaporworks.BIG_SAMSUNG_PHONE);((PhoneItem)demoPhone.getItem()).setStoredEnergy(demoPhone,PhoneItem.CAPACITY);
        player.setItemInHand(InteractionHand.MAIN_HAND,demoPhone);PhoneService.open(player);server.getPlayerList().getPlayersByUUID().put(player.getUUID(),player);
        var completed=new java.util.concurrent.atomic.AtomicInteger();
        check(PhoneTransfers.queue(player,"Тест",2500,completed::incrementAndGet),"Transfer starts with one bounded queue slot");
        check(!PhoneTransfers.queue(player,"Дубль",1,completed::incrementAndGet),"Concurrent transfer cannot replace queued data");
        PhoneTransfers.tick(server);check(completed.get()==0&&PhoneTransfers.progress(player.getUUID())>0,"Weak surface signal throttles a real queued transfer");
        PhoneTransfers.tick(server);check(completed.get()==0,"Transfer waits for all bytes");PhoneTransfers.tick(server);check(completed.get()==1,"Throttled transfer completes exactly once");
        buildTower(level,towerPos);CellularNetwork.register(level,towerPos);CellularNetwork.forget(player.getUUID());
        PhoneTransfers.queue(player,"Тест",2500,completed::incrementAndGet);PhoneTransfers.tick(server);
        check(completed.get()==2,"Nearby tower accelerates actual transfer to one tick");
        PhoneTransfers.queue(player,"Отмена",100000,completed::incrementAndGet);PhoneTransfers.cancel(player.getUUID());PhoneTransfers.tick(server);
        check(completed.get()==2&&PhoneTransfers.label(player.getUUID()).isEmpty(),"Cancel discards pending completion");
        level.setBlockAndUpdate(towerPos,Blocks.AIR.defaultBlockState());var roof=new BlockPos(0,100,0);level.setBlockAndUpdate(roof,Blocks.STONE.defaultBlockState());player.setPos(.5,0,.5);CellularNetwork.forget(player.getUUID());
        check(CellularNetwork.bars(player)==0,"Deep underground without tower has no cellular coverage");
        PhoneTransfers.queue(player,"Нет сети",2500,completed::incrementAndGet);PhoneTransfers.tick(server);
        check(completed.get()==2&&PhoneTransfers.progress(player.getUUID())==0,"No signal pauses transfer without sending media");
        level.setBlockAndUpdate(roof,Blocks.AIR.defaultBlockState());player.setPos(.5,80,.5);CellularNetwork.forget(player.getUUID());
        for(int tick=0;tick<3;tick++)PhoneTransfers.tick(server);check(completed.get()==3,"Transfer resumes when coverage returns");
        PhoneTransfers.queue(player,"Смена телефона",100000,completed::incrementAndGet);player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);PhoneTransfers.tick(server);
        check(completed.get()==3&&PhoneTransfers.label(player.getUUID()).isEmpty(),"Putting phone away cancels pending media");
        PhoneService.handle(player,new PhonePayload.Action("close","","",0));server.getPlayerList().getPlayersByUUID().remove(player.getUUID());
        clearTower(level,towerPos);
        var vape=Vaporworks.XROS_4;var stack=new ItemStack(vape);
        player.setItemInHand(InteractionHand.MAIN_HAND,stack);
        var bottles=bottle(20,10);bottles.setCount(2);player.setItemInHand(InteractionHand.OFF_HAND,bottles);
        vape.use(level,player,InteractionHand.MAIN_HAND);
        check(data(stack).getIntOr("liquid_u",0)==3000,"Refill stops at actual 3ml tank capacity");
        check(data(stack).getIntOr("nicotine",0)==20,"Refill transfers strength");
        int total=data(stack).getIntOr("liquid_u",0);
        for(int i=0;i<player.getInventory().getContainerSize();i++){
            var s=player.getInventory().getItem(i);if(s.getItem() instanceof JuiceItem j)total+=j.remaining(s)*s.getCount();
        }
        check(total==20000,"Splitting a stacked bottle preserves every liquid unit");
        check(bottles.getCount()==1,"Only one bottle from the stack is opened");
        CustomData.update(DataComponents.CUSTOM_DATA,stack,t->t.putInt("liquid_u",1000));
        var zero=bottle(0,30);player.setItemInHand(InteractionHand.OFF_HAND,zero);vape.use(level,player,InteractionHand.MAIN_HAND);
        check(data(stack).getIntOr("nicotine",0)==6,"Strength mixes in proportion to actually poured liquid");
        check(((JuiceItem)zero.getItem()).remaining(zero)==28000,"30ml bottle retains 28ml after a 2ml top-up");
        var old=new ItemStack(Vaporworks.AURA_DISPOSABLE);var tag=new CompoundTag();tag.putBoolean("initialized",true);tag.putInt("liquid_u",6000);old.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));
        Vaporworks.AURA_DISPOSABLE.initialize(old);
        check(data(old).getIntOr("liquid_u",0)==1500,"Old half-full 12ml disposable migrates to half-full 3ml");
        Vaporworks.AURA_DISPOSABLE.initialize(old);check(data(old).getIntOr("liquid_u",0)==1500,"Migration runs only once");
        CustomData.update(DataComponents.CUSTOM_DATA,old,t->t.putInt("liquid_u",0));Vaporworks.AURA_DISPOSABLE.initialize(old);
        check(data(old).getIntOr("liquid_u",-1)==0,"Empty old disposable is never refilled by initialization");
        CustomData.update(DataComponents.CUSTOM_DATA,stack,t->t.putInt("liquid_u",100000));
        vape.initialize(stack);
        check(data(stack).getIntOr("liquid_u",0)==100000,"NBT overfill survives vape initialization");
        player.setItemInHand(InteractionHand.MAIN_HAND,stack);
        player.setItemInHand(InteractionHand.OFF_HAND,zero);
        vape.use(level,player,InteractionHand.MAIN_HAND);
        check(data(stack).getIntOr("liquid_u",0)==100000&&((JuiceItem)zero.getItem()).remaining(zero)==28000,"Normal refill preserves overfill and consumes no bottle");
        player.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Vaporworks.INFINITE_JUICE));
        vape.use(level,player,InteractionHand.MAIN_HAND);
        check(data(stack).getIntOr("liquid_u",0)==100000,"Infinite refill cannot truncate NBT overfill on flavor change");
        var overfilled=new ItemStack(Vaporworks.AURA_DISPOSABLE);
        CustomData.update(DataComponents.CUSTOM_DATA,overfilled,t->t.putInt("liquid",100));
        Vaporworks.AURA_DISPOSABLE.initialize(overfilled);
        check(data(overfilled).getIntOr("liquid_u",0)==100000,"Legacy NBT overfill bypasses disposable capacity migration");
        CustomData.update(DataComponents.CUSTOM_DATA,overfilled,t->t.putInt("liquid_u",200000));
        Vaporworks.AURA_DISPOSABLE.initialize(overfilled);
        check(data(overfilled).getIntOr("liquid_u",0)==200000,"Current disposable NBT overfill survives initialization");
        var bank=new ItemStack(Vaporworks.POWERBANK);Vaporworks.POWERBANK.setStoredEnergy(bank,1000);
        var phone=new ItemStack(Vaporworks.BIG_SAMSUNG_PHONE);
        check(Vaporworks.POWERBANK.transfer(bank,phone)==256,"Basic bank honors its output rate");
        check(PhoneItem.charge(phone)==256&&Vaporworks.POWERBANK.getStoredEnergy(bank)==744,"Bank and phone conserve FE exactly");
        ((PhoneItem)phone.getItem()).setStoredEnergy(phone,PhoneItem.CAPACITY-10);
        check(Vaporworks.POWERBANK.transfer(bank,phone)==10&&PhoneItem.charge(phone)==PhoneItem.CAPACITY,"No overcharge at receiver capacity");
        var rechargeable=new ItemStack(Vaporworks.NOVA_DISPOSABLE);Vaporworks.NOVA_DISPOSABLE.initialize(rechargeable);Vaporworks.NOVA_DISPOSABLE.setStoredEnergy(rechargeable,0);
        check(Vaporworks.POWERBANK.transfer(bank,rechargeable)==256,"Rechargeable disposable accepts bank energy");
        long before=Vaporworks.POWERBANK.getStoredEnergy(bank);
        check(Vaporworks.POWERBANK.transfer(bank,old)==0&&Vaporworks.POWERBANK.getStoredEnergy(bank)==before,"Non-rechargeable disposable rejects energy without consuming bank FE");
        var pro=new ItemStack(Vaporworks.POWERBANK_PRO);Vaporworks.POWERBANK_PRO.setStoredEnergy(pro,1000);vape.setStoredEnergy(stack,0);
        check(Vaporworks.POWERBANK_PRO.transfer(pro,stack)==300,"Pro bank respects vape 300 FE input limit");
        Vaporworks.POWERBANK_PRO.setStoredEnergy(pro,7);check(Vaporworks.POWERBANK_PRO.transfer(pro,stack)==7,"Last few FE transfer without energy creation");
        check(Vaporworks.POWERBANK_PRO.transfer(pro,stack)==0,"Empty bank cannot charge");
        player.setItemInHand(InteractionHand.MAIN_HAND,bank);
        var storage=EnergyStorage.ITEM.find(bank,ContainerItemContext.ofPlayerHand(player,InteractionHand.MAIN_HAND));
        check(storage!=null&&storage.getCapacity()==160000,"Powerbank is visible to actual FE chargers");
        long energy=Vaporworks.POWERBANK.getStoredEnergy(bank);
        try(var tx=Transaction.openOuter()){check(storage.insert(10000,tx)==1024,"Powerbank FE input rate respected");}
        check(Vaporworks.POWERBANK.getStoredEnergy(player.getMainHandItem())==energy,"Aborted charger transaction rolls back");
        try(var tx=Transaction.openOuter()){storage.insert(10000,tx);tx.commit();}
        check(Vaporworks.POWERBANK.getStoredEnergy(player.getMainHandItem())==energy+1024,"Committed FE charging updates the actual bank");
        player.setItemInHand(InteractionHand.MAIN_HAND,stack);vape.setStoredEnergy(stack,12000);
        vape.releaseUsing(stack,level,player,72000-80);
        check(player.hasEffect(MobEffects.SLOWNESS)&&!RespiratoryState.cough(player),"Long draw causes a cough with cooldown");
        for(int i=0;i<5;i++)RespiratoryState.puff(player,20,20,25);
        check(player.hasEffect(MobEffects.NAUSEA)&&player.hasEffect(MobEffects.WEAKNESS),"Rapid consecutive puffs cause bad effects across devices");
        player.setPos(512.5,80,512.5);player.setYRot(0);player.setXRot(0);level.getChunk(32,32);
        var front=mob(level,true,512.5,80,515.5);var back=mob(level,true,512.5,80,510.5);var healthy=mob(level,false,513,80,515.5);
        for(int x=511;x<=514;x++)for(int y=80;y<=83;y++)level.setBlock(new BlockPos(x,y,514),Blocks.STONE.defaultBlockState(),3);
        RespiratoryState.exhale(player);check(!front.hasEffect(MobEffects.SLOWNESS),"Wall blocks smoke exposure");
        for(int x=511;x<=514;x++)for(int y=80;y<=83;y++)level.setBlock(new BlockPos(x,y,514),Blocks.AIR.defaultBlockState(),3);
        RespiratoryState.exhale(player);
        check(front.hasEffect(MobEffects.SLOWNESS),"Asthmatic mob in the smoke plume coughs");
        check(!back.hasEffect(MobEffects.SLOWNESS),"Smoke does not hit a mob behind the smoker");
        check(!healthy.hasEffect(MobEffects.SLOWNESS),"Healthy mob does not gain an asthma reaction");
        boolean stable=true;for(int i=0;i<100;i++)stable&=!RespiratoryState.hasAsthma(healthy);check(stable,"Negative asthma result is retained instead of rerolled");
        check(SmokeHealth.strain(100,4000,0,20,0,10)==9,"Taking a break clears accumulated strain");
        front.discard();back.discard();healthy.discard();
        System.out.println("VAPOR_CARE_OK: "+checks+" checks passed");return checks;
    }
    private static Mob mob(ServerLevel level,boolean asthma,double x,double y,double z){
        Mob mob=(Mob)net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(net.minecraft.resources.Identifier.withDefaultNamespace("cow")).create(level,EntitySpawnReason.COMMAND);
        long seed=0;while((RandomSource.create(seed).nextInt(100)<8)!=asthma)seed++;
        mob.getRandom().setSeed(seed);check(RespiratoryState.hasAsthma(mob)==asthma,"Known asthma roll stored");
        mob.setPos(x,y,z);mob.setNoAi(true);level.addFreshEntity(mob);return mob;
    }
}
