package com.createfly.vaporworks.client;

import com.createfly.vaporworks.*;
import de.maxhenkel.voicechat.api.opus.*;
import java.util.*;
import java.util.concurrent.*;

/** Optional SVC implementation. Recording never sends raw microphone audio to the server. */
final class PhoneRoundSound {
    private static OpusEncoder encoder;
    private static ScheduledExecutorService playback;
    static void begin(){
        var api=PhoneRoundAudio.api;if(api==null||api.isDisabled()||api.isDisconnected())throw new IllegalStateException("Подключите Simple Voice Chat и микрофон");
        encoder=api.createEncoder();PhoneRoundAudio.recorder=e->{synchronized(PhoneRoundSound.class){if(encoder==null)return;try{PhoneRoundClient.audio(encoder.encode(e.getRawAudio()));}catch(Exception failure){PhoneRoundClient.failure="Не удалось записать микрофон";}}};
    }
    static synchronized void end(){PhoneRoundAudio.recorder=null;if(encoder!=null){encoder.close();encoder=null;}}
    static synchronized void stop(){if(playback!=null){playback.shutdownNow();playback=null;}}
    static synchronized void play(PhoneRoundData media,long start){
        stop();var api=PhoneRoundAudio.api;if(api==null||api.isDisabled())throw new IllegalStateException("Включите Simple Voice Chat для звука");
        var channel=api.createStaticAudioChannel(UUID.randomUUID());var decoder=api.createDecoder();
        playback=Executors.newSingleThreadScheduledExecutor(r->{var t=new Thread(r,"Phone round audio");t.setDaemon(true);return t;});
        var executor=playback;var index=new java.util.concurrent.atomic.AtomicInteger();
        executor.scheduleAtFixedRate(()->{try{int i=index.get();int time=(int)((System.nanoTime()-start)/1_000_000);if(i>=media.audio().size()){executor.shutdown();return;}var frame=media.audio().get(i);if(time>=frame.millis()){index.incrementAndGet();channel.play(decoder.decode(frame.bytes()));}}catch(Exception e){executor.shutdown();PhoneRoundClient.failure="Не удалось воспроизвести звук";}},0,5,TimeUnit.MILLISECONDS);
        Thread.ofVirtual().start(()->{try{executor.awaitTermination(35,TimeUnit.SECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}finally{decoder.close();}});
    }
}
