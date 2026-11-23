package com.createfly.vaporworks.client;

import com.createfly.vaporworks.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.EntityBoundSoundInstance;
import net.minecraft.sounds.SoundSource;
import java.util.*;

/** Separate instances per phone: stopping one call never silences another. */
final class PhoneAlertAudio {
    private static final Map<Integer,EntityBoundSoundInstance> RINGS=new HashMap<>();
    static long vibrationUntil;
    static void receive(Minecraft client,PhonePayload.Alert alert){
        if(alert.sound()==-1){var old=RINGS.remove(alert.entityId());if(old!=null)client.getSoundManager().stop(old);if(client.player!=null&&client.player.getId()==alert.entityId())vibrationUntil=0;return;}
        if(alert.sound()<0||alert.sound()>7||client.level==null)return;
        var owner=client.level.getEntity(alert.entityId());if(owner==null)return;
        boolean ring=alert.sound()<3||alert.sound()==6;
        RINGS.entrySet().removeIf(e->!client.getSoundManager().isActive(e.getValue()));
        var sound=new EntityBoundSoundInstance(PhoneAlerts.sound(alert.sound()),SoundSource.PLAYERS,alert.sound()>=6?0.5f:0.8f,1f,owner,owner.getRandom().nextLong());
        if(ring){var old=RINGS.put(owner.getId(),sound);if(old!=null)client.getSoundManager().stop(old);}
        client.getSoundManager().play(sound);
        if(alert.sound()>=6&&client.player==owner)vibrationUntil=System.currentTimeMillis()+(ring?1200:500);
    }
    static void clear(Minecraft client){RINGS.values().forEach(client.getSoundManager()::stop);RINGS.clear();vibrationUntil=0;}
    private PhoneAlertAudio(){}
}
