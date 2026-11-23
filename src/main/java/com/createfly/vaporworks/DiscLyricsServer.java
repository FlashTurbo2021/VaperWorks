package com.createfly.vaporworks;

import java.util.*;
import net.fabricmc.fabric.api.networking.v1.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerLevel;

/** Optional CustomDiscs metadata; the audio client decides whether any channel is audible. */
final class DiscLyricsServer {
    private static int ticks;
    static void init(){
        PayloadTypeRegistry.clientboundPlay().register(DiscLyricsPayload.TYPE,DiscLyricsPayload.CODEC);
        ServerTickEvents.END_SERVER_TICK.register(server->{
            if(++ticks%5!=0)return;
            try{
                var type=Class.forName("space.subkek.customdiscs.fabric.CustomDiscs");var manager=type.getField("manager").get(null);if(manager==null)return;
                var method=manager.getClass().getMethod("lyrics",ServerLevel.class);
                for(var level:server.getAllLevels()){
                    Object entries=method.invoke(manager,level);
                    var payload=new DiscLyricsPayload(PhoneData.JSON.toJson(entries));
                    for(var p:level.players())if(ServerPlayNetworking.canSend(p,DiscLyricsPayload.TYPE))ServerPlayNetworking.send(p,payload);
                }
            }catch(ReflectiveOperationException ignored){} // Older CustomDiscs remains usable without lyrics.
        });
    }
}
