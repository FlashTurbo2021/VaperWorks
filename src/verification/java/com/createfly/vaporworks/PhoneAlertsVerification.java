package com.createfly.vaporworks;

import com.mojang.authlib.GameProfile;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionHand;
import net.minecraft.network.RegistryFriendlyByteBuf;
import io.netty.buffer.Unpooled;

final class PhoneAlertsVerification {
    static int run(MinecraftServer server){
        int checks=0;
        var phone=new ItemStack(Vaporworks.BIG_SAMSUNG_PHONE);
        ((PhoneItem)phone.getItem()).setStoredEnergy(phone,PhoneItem.CAPACITY);
        check(PhoneAlerts.alert(phone,true)==0,"Legacy phone defaults to audible ringtone");checks++;
        for(int i=0;i<3;i++){
            PhoneAlerts.setting(phone,"ringtone",i);PhoneAlerts.setting(phone,"notification",i);
            check(PhoneAlerts.alert(phone,true)==i&&PhoneAlerts.alert(phone,false)==i+3,"Independent ring/message selection");checks++;
        }
        PhoneAlerts.setting(phone,"mode",1);
        check(PhoneAlerts.alert(phone,true)==6&&PhoneAlerts.alert(phone,false)==7,"Vibration substitutes both alerts");checks++;
        PhoneAlerts.setting(phone,"mode",2);
        check(PhoneAlerts.alert(phone,true)==-1&&PhoneAlerts.alert(phone,false)==-1,"Silent disables both alerts");checks++;
        check(PhoneAlerts.alert(ItemStack.EMPTY,true)==-1,"No alert without a phone");checks++;
        check(PhoneAlerts.radius(0)==12&&PhoneAlerts.radius(3)==8&&PhoneAlerts.radius(6)==3,"Separate hearing radii");checks++;
        PhoneAlerts.setting(phone,"mode",999);
        check(PhoneAlerts.setting(phone,"mode")==2,"Reject excessive mode");checks++;
        PhoneAlerts.setting(phone,"mode",-1);
        check(PhoneAlerts.setting(phone,"mode")==0,"Reject negative mode");checks++;
        PhoneAlerts.setting(phone,"ringtone",2);
        var copy=phone.copy();PhoneAlerts.setting(phone,"ringtone",0);
        check(PhoneAlerts.setting(copy,"ringtone")==2,"Settings belong to each phone item");checks++;
        var encoded=ItemStack.CODEC.encodeStart(server.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE),copy).getOrThrow();
        var decoded=ItemStack.CODEC.parse(server.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE),encoded).getOrThrow();
        check(PhoneAlerts.setting(decoded,"ringtone")==2&&PhoneItem.charge(decoded)==PhoneItem.CAPACITY,"Item save/load keeps settings and charge");checks++;
        var p=new ServerPlayer(server,server.overworld(),new GameProfile(java.util.UUID.randomUUID(),"AlertTest"),ClientInformation.createDefault());
        p.getInventory().setItem(8,decoded);
        check(PhoneAlerts.phone(p)==decoded,"Pocket phone receives alerts");checks++;
        ((PhoneItem)decoded.getItem()).setStoredEnergy(decoded,0);
        check(PhoneAlerts.phone(p).isEmpty(),"Discharged phone does not ring");checks++;
        p.setItemInHand(InteractionHand.OFF_HAND,copy);
        check(PhoneAlerts.phone(p)==copy,"Offhand phone supported");checks++;
        var buf=new RegistryFriendlyByteBuf(Unpooled.buffer(),server.registryAccess());
        try{for(int value=-1;value<=7;value++){var packet=new PhonePayload.Alert(42,value);PhonePayload.Alert.CODEC.encode(buf,packet);check(PhonePayload.Alert.CODEC.decode(buf).equals(packet),"Alert and targeted stop packet roundtrip");checks++;}}finally{buf.release();}
        return checks;
    }
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
}
