package com.createfly.vaporworks;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

/** Phone-local settings and server-authoritative, positional alerts. */
public final class PhoneAlerts {
    public static final String[] MODES={"Звук","Вибрация","Без звука"};
    public static final String[] RINGTONES={"Орбита","Кристалл","Волна"};
    public static final String[] NOTIFICATIONS={"Капля","Искра","Импульс"};
    public static int setting(ItemStack phone,String name){
        return Math.clamp(phone.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getIntOr("phone_"+name,0),0,2);
    }
    public static void setting(ItemStack phone,String name,int value){
        if(!name.equals("mode")&&!name.equals("ringtone")&&!name.equals("notification"))return;
        CustomData.update(DataComponents.CUSTOM_DATA,phone,t->t.putInt("phone_"+name,Math.clamp(value,0,2)));
    }
    static ItemStack phone(ServerPlayer p){
        if(PhoneItem.charge(p.getMainHandItem())>=PhoneItem.USAGE_PER_TICK)return p.getMainHandItem();
        if(PhoneItem.charge(p.getOffhandItem())>=PhoneItem.USAGE_PER_TICK)return p.getOffhandItem();
        for(int i=0;i<36;i++){var item=p.getInventory().getItem(i);if(PhoneItem.charge(item)>=PhoneItem.USAGE_PER_TICK)return item;}
        return ItemStack.EMPTY;
    }
    static int alert(ItemStack phone,boolean ring){
        if(phone.isEmpty())return -1;
        int mode=setting(phone,"mode");
        return mode==2?-1:mode==1?(ring?6:7):(ring?setting(phone,"ringtone"):3+setting(phone,"notification"));
    }
    public static int radius(int sound){return sound<0?0:sound>=6?3:sound<3?12:8;}
    public static SoundEvent sound(int index){return switch(index){
        case 0,1,2 -> VaporSounds.PHONE_RINGTONES[index];
        case 3,4,5 -> VaporSounds.PHONE_NOTIFICATIONS[index-3];
        default -> VaporSounds.PHONE_VIBRATION;
    };}
    static void emit(ServerPlayer owner,int sound){
        if(sound<0)return;
        var packet=new PhonePayload.Alert(owner.getId(),sound);
        for(var listener:owner.level().getServer().getPlayerList().getPlayers())
            if(listener.level()==owner.level()&&listener.distanceToSqr(owner)<=radius(sound)*radius(sound)&&listener.connection!=null&&ServerPlayNetworking.canSend(listener,PhonePayload.Alert.TYPE))
                ServerPlayNetworking.send(listener,packet);
    }
    static void ring(ServerPlayer owner){emit(owner,alert(phone(owner),true));}
    static void notification(ServerPlayer owner){emit(owner,alert(phone(owner),false));}
    static void stop(ServerPlayer owner){
        for(var listener:owner.level().getServer().getPlayerList().getPlayers())
            if(listener.connection!=null&&ServerPlayNetworking.canSend(listener,PhonePayload.Alert.TYPE))ServerPlayNetworking.send(listener,new PhonePayload.Alert(owner.getId(),-1));
    }
    private PhoneAlerts(){}
}
