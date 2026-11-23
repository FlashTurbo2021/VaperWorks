package com.createfly.vaporworks;

import de.maxhenkel.voicechat.api.*;
import de.maxhenkel.voicechat.api.audiochannel.StaticAudioChannel;
import de.maxhenkel.voicechat.api.events.*;
import java.util.*;
import java.util.concurrent.*;

/** Voice callbacks never read or mutate Minecraft world/account data. */
public final class PhoneVoicePlugin implements VoicechatPlugin, PhoneVoice.Backend {
    private volatile VoicechatServerApi api;
    private final Set<UUID> mutedMicrophones=ConcurrentHashMap.newKeySet(),mutedSpeakers=ConcurrentHashMap.newKeySet();
    private final ConcurrentMap<UUID,Long> tail=new ConcurrentHashMap<>();
    private final ConcurrentMap<UUID,Integer> signals=new ConcurrentHashMap<>();
    private final ConcurrentMap<UUID,java.util.concurrent.atomic.AtomicLong> sequences=new ConcurrentHashMap<>();
    private final ConcurrentMap<UUID,UUID> routes=new ConcurrentHashMap<>();
    private final ConcurrentMap<UUID,Recording> recordings=new ConcurrentHashMap<>();
    private final ConcurrentMap<UUID,StaticAudioChannel> channels=new ConcurrentHashMap<>();
    private final ConcurrentMap<UUID,ScheduledFuture<?>> playback=new ConcurrentHashMap<>();
    private ScheduledExecutorService audio;
    private static final class Recording {
        final ArrayList<byte[]> frames=new ArrayList<>();
        final long start=System.nanoTime();
        synchronized void add(byte[] frame) {
            int index=(int)((System.nanoTime()-start)/20_000_000L);
            if(index>=1500 || frame.length==0 || frame.length>4096)return;
            while(frames.size()<index)frames.add(new byte[0]);
            if(frames.size()<=index)frames.add(frame.clone());
        }
        synchronized byte[][] finish(){return frames.toArray(byte[][]::new);}
    }
    @Override public String getPluginId(){return "vaporworks_phone";}
    @Override public void registerEvents(EventRegistration events){
        events.registerEvent(ClientVoicechatInitializationEvent.class,e->PhoneRoundAudio.api=e.getVoicechat());
        events.registerEvent(ClientSoundEvent.class,PhoneRoundAudio::sound);
        events.registerEvent(OpenALSoundEvent.Post.class,PhoneRoundAudio::disc);
        events.registerEvent(VoicechatServerStartedEvent.class,e->{
            api=e.getVoicechat();audio=Executors.newSingleThreadScheduledExecutor(r->{Thread t=new Thread(r,"Vaporworks phone audio");t.setDaemon(true);return t;});
            PhoneVoice.backend=this;
        });
        events.registerEvent(VoicechatServerStoppedEvent.class,e->{clear();api=null;PhoneVoice.backend=null;});
        events.registerEvent(MicrophonePacketEvent.class,e->{
            if(e.isCancelled() || e.getSenderConnection()==null)return;
            UUID from=e.getSenderConnection().getPlayer().getUuid();
            Recording recording=recordings.get(from);
            UUID to=routes.get(from);
            if(recording==null && to==null){
                Long until=tail.get(from);if(until!=null){if(System.nanoTime()<until)e.cancel();else tail.remove(from,until);}return;
            }
            e.cancel();
            if(recording!=null)recording.add(e.getPacket().getOpusEncodedData());
            if(to!=null && !mutedMicrophones.contains(from) && !mutedSpeakers.contains(to) && connected(to)&&CellularNetwork.transmit(signals.getOrDefault(from,4),sequences.computeIfAbsent(from,k->new java.util.concurrent.atomic.AtomicLong()).getAndIncrement()))channel(to).send(e.getPacket());
        });
    }
    @Override public boolean connected(UUID id){
        var a=api;if(a==null)return false;var c=a.getConnectionOf(id);
        return c!=null && c.isConnected() && !c.isDisabled();
    }
    private StaticAudioChannel channel(UUID id){
        return channels.computeIfAbsent(id,key->{var c=api.createStaticAudioChannel(UUID.randomUUID());c.setBypassGroupIsolation(true);c.addTarget(api.getConnectionOf(key));return c;});
    }
    @Override public void signal(UUID id,int bars){signals.put(id,Math.clamp(bars,0,4));}
    @Override public void callAudio(UUID id,boolean microphoneMuted,boolean speakerMuted){
        if(!routes.containsKey(id))return;
        if(microphoneMuted)mutedMicrophones.add(id);else mutedMicrophones.remove(id);
        if(speakerMuted)mutedSpeakers.add(id);else mutedSpeakers.remove(id);
    }
    @Override public void route(UUID from,UUID to){stop(from);routes.put(from,to);}
    @Override public void stop(UUID id){
        mutedMicrophones.remove(id);mutedSpeakers.remove(id);signals.remove(id);sequences.remove(id);
        if(routes.remove(id)!=null | recordings.remove(id)!=null)tail.put(id,System.nanoTime()+1_000_000_000L);
        var task=playback.remove(id);if(task!=null)task.cancel(false);
        var c=channels.remove(id);if(c!=null){c.clearTargets();c.flush();}
    }
    @Override public void record(UUID id){stop(id);recordings.put(id,new Recording());}
    @Override public byte[][] finish(UUID id){var r=recordings.remove(id);if(r!=null)tail.put(id,System.nanoTime()+1_000_000_000L);return r==null?new byte[0][]:r.finish();}
    @Override public void play(UUID id,byte[][] frames){
        stop(id);if(!connected(id)||audio==null)return;
        var c=channel(id);var index=new java.util.concurrent.atomic.AtomicInteger();
        playback.put(id,audio.scheduleAtFixedRate(()->{
            try {
                int i=index.getAndIncrement();
                if(i>=frames.length || !connected(id)){stop(id);return;}
                // RFC 6716 silence keeps pauses without inventing recorded speech.
                c.send(frames[i].length==0?new byte[]{(byte)0xF8,(byte)0xFF,(byte)0xFE}:frames[i]);
            }catch(RuntimeException failure){stop(id);}
        },20,20,TimeUnit.MILLISECONDS));
    }
    @Override public void clear(){
        if(audio!=null)audio.shutdownNow();
        for(UUID id:List.copyOf(channels.keySet()))stop(id);
        signals.clear();sequences.clear();routes.clear();recordings.clear();playback.clear();tail.clear();mutedMicrophones.clear();mutedSpeakers.clear();
    }
}
