package com.createfly.vaporworks.client;

import com.createfly.vaporworks.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import org.lwjgl.openal.AL10;

/** Public optional bridge consumed by WorldLyrics through reflection. */
public final class DiscLyricsClient {
    private record Heard(long at,float gain){}
    private record Entry(String channel,String name,double position,double duration,double x,double y,double z,double radius){}
    private static final Map<String,Heard> heard=new ConcurrentHashMap<>();
    private static List<Entry> entries=List.of();
    private static long received;
    private static Object level;
    static void init(){
        PhoneNetwork.receive(DiscLyricsPayload.TYPE,(packet,ctx)->ctx.client().execute(()->{
            try{var data=PhoneData.JSON.fromJson(packet.json(),Entry[].class);entries=data==null?List.of():List.of(data);received=System.nanoTime();}catch(RuntimeException ignored){entries=List.of();}
        }));
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(c->{if(level!=c.level){level=c.level;entries=List.of();heard.clear();received=0;}});
        PhoneRoundAudio.discListener=e->{if(!"music_discs".equals(e.getCategory()))return;
            float gain=AL10.alGetSourcef(e.getSource(),AL10.AL_GAIN);
            heard.put(e.getChannelId().toString(),new Heard(System.nanoTime(),gain));
            if(heard.size()>512)heard.entrySet().removeIf(v->System.nanoTime()-v.getValue().at()>1_000_000_000L);
        };
        ClientPlayConnectionEvents.DISCONNECT.register((h,c)->{entries=List.of();heard.clear();received=0;});
    }
    public static Map<String,Object> current(){
        var c=Minecraft.getInstance();long now=System.nanoTime();
        if(c.level==null||c.player==null||c.isPaused()||now-received>750_000_000L)return Map.of();
        var api=PhoneRoundAudio.api;if(api==null||api.isDisabled()||api.isDisconnected())return Map.of();
        Entry best=null;double loudest=0;
        for(var e:entries){var h=heard.get(e.channel());if(h==null||now-h.at()>350_000_000L||h.gain()<=0||e.radius()<=0)continue;
            double distance=c.player.getEyePosition().distanceTo(new net.minecraft.world.phys.Vec3(e.x(),e.y(),e.z()));if(distance>=e.radius())continue;
            if(api.getVolumeConfig().getCategoryVolume("music_discs")<=0||api.getVolumeConfig().getVolume(UUID.fromString(e.channel()))<=0)continue;
            double gain=DiscLyricsAudibility.gain(h.gain(),now-h.at(),distance,e.radius());if(gain>loudest){loudest=gain;best=e;}
        }
        if(best==null)return Map.of();
        return Map.of("name",best.name(),"position",Math.max(0,best.position()+(now-received)/1e9-.1),"duration",best.duration());
    }
    private DiscLyricsClient(){}
}
