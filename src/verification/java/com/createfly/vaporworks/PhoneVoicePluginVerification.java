package com.createfly.vaporworks;

import de.maxhenkel.voicechat.api.*;
import de.maxhenkel.voicechat.api.audiochannel.StaticAudioChannel;
import de.maxhenkel.voicechat.api.events.*;
import de.maxhenkel.voicechat.api.packets.MicrophonePacket;
import java.lang.reflect.Proxy;
import java.util.*;
import java.util.function.*;
import java.util.concurrent.atomic.*;

/** Exercise the actual plugin callbacks against the installed Voice Chat API interfaces. */
final class PhoneVoicePluginVerification {
    static int run(){
        Map<Class<?>,Consumer<?>> handlers=new HashMap<>();AtomicInteger sent=new AtomicInteger();AtomicReference<UUID> target=new AtomicReference<>();
        UUID a=UUID.randomUUID(),b=UUID.randomUUID();var real=PhoneVoice.backend;
        var plugin=new PhoneVoicePlugin();
        try {
            var player=proxy(de.maxhenkel.voicechat.api.ServerPlayer.class,(name,args)->name.equals("getUuid")?a:null);
            var connection=proxy(VoicechatConnection.class,(name,args)->switch(name){case "getPlayer"->player;case "isConnected","isInstalled"->true;case "isDisabled"->false;default->null;});
            var channel=proxy(StaticAudioChannel.class,(name,args)->{if(name.equals("send"))sent.incrementAndGet();if(name.equals("addTarget"))target.set(b);return null;});
            var api=proxy(VoicechatServerApi.class,(name,args)->switch(name){case "getConnectionOf"->connection;case "createStaticAudioChannel"->channel;default->null;});
            plugin.registerEvents(new EventRegistration(){public <T extends Event>void registerEvent(Class<T> type,Consumer<T> handler,int priority){handlers.put(type,handler);}});
            fire(handlers,VoicechatServerStartedEvent.class,proxy(VoicechatServerStartedEvent.class,(name,args)->name.equals("getVoicechat")?api:null));
            if(PhoneVoice.backend!=plugin||!plugin.connected(a))throw new AssertionError("Plugin initialization");
            var packet=proxy(MicrophonePacket.class,(name,args)->name.equals("getOpusEncodedData")?new byte[]{1,2,3}:null);
            AtomicBoolean cancelled=new AtomicBoolean();
            var event=proxy(MicrophonePacketEvent.class,(name,args)->switch(name){case "getSenderConnection"->connection;case "getPacket"->packet;case "isCancelled"->cancelled.get();case "cancel"->{cancelled.set(true);yield true;}default->null;});
            fire(handlers,MicrophonePacketEvent.class,event);
            if(cancelled.get()||sent.get()!=0)throw new AssertionError("Idle mic must retain normal voice chat");
            plugin.route(a,b);fire(handlers,MicrophonePacketEvent.class,event);
            if(!cancelled.get()||sent.get()!=1||!b.equals(target.get()))throw new AssertionError("Private call routing/cancellation");
            plugin.callAudio(a,true,false);cancelled.set(false);fire(handlers,MicrophonePacketEvent.class,event);
            if(!cancelled.get()||sent.get()!=1)throw new AssertionError("Muted call microphone must be consumed without proximity leak");
            plugin.callAudio(a,false,false);cancelled.set(false);fire(handlers,MicrophonePacketEvent.class,event);
            if(!cancelled.get()||sent.get()!=2)throw new AssertionError("Unmuting resumes private call audio");
            plugin.route(b,a);plugin.callAudio(b,false,true);cancelled.set(false);fire(handlers,MicrophonePacketEvent.class,event);
            if(!cancelled.get()||sent.get()!=2)throw new AssertionError("Speaker mute blocks incoming call audio");
            plugin.callAudio(b,false,false);cancelled.set(false);fire(handlers,MicrophonePacketEvent.class,event);
            if(!cancelled.get()||sent.get()!=3)throw new AssertionError("Enabling speaker resumes incoming call audio");
            plugin.signal(a,0);cancelled.set(false);fire(handlers,MicrophonePacketEvent.class,event);
            if(!cancelled.get()||sent.get()!=3)throw new AssertionError("Zero signal consumes call audio without proximity leak");
            plugin.signal(a,4);cancelled.set(false);fire(handlers,MicrophonePacketEvent.class,event);
            if(!cancelled.get()||sent.get()!=4)throw new AssertionError("Strong signal restores private call audio");
            plugin.stop(a);cancelled.set(false);fire(handlers,MicrophonePacketEvent.class,event);
            if(!cancelled.get()||sent.get()!=4)throw new AssertionError("Call tail must not leak to proximity");
            plugin.record(a);cancelled.set(false);fire(handlers,MicrophonePacketEvent.class,event);
            byte[][] frames=plugin.finish(a);
            if(!cancelled.get()||frames.length!=1||!Arrays.equals(frames[0],new byte[]{1,2,3}))throw new AssertionError("Records only explicitly armed user");
            cancelled.set(false);fire(handlers,MicrophonePacketEvent.class,event);
            if(!cancelled.get())throw new AssertionError("Recording tail must not leak to proximity");
            plugin.play(b,frames);
            if(sent.get()!=4)throw new AssertionError("Playback is scheduled, not an immediate burst");
            return 13;
        } finally {plugin.clear();PhoneVoice.backend=real;}
    }
    @SuppressWarnings("unchecked") private static <T>T proxy(Class<T> type,BiFunction<String,Object[],Object> handler){
        return (T)Proxy.newProxyInstance(type.getClassLoader(),new Class[]{type},(p,m,args)->{
            Object result=handler.apply(m.getName(),args);
            if(result==null&&m.getReturnType()==boolean.class)return false;
            if(result==null&&m.getReturnType()==int.class)return 0;
            return result;
        });
    }
    @SuppressWarnings("unchecked")private static <T>void fire(Map<Class<?>,Consumer<?>> handlers,Class<T> type,T event){((Consumer<T>)handlers.get(type)).accept(event);}
}
