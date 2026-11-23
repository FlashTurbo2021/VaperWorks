package com.createfly.vaporworks;

import java.util.UUID;

/** Optional voice chat boundary: the base mod can load without the voice chat API. */
public final class PhoneVoice {
    public interface Backend {
        boolean connected(UUID id);
        void route(UUID from,UUID to);
        void stop(UUID id);
        void record(UUID id);
        byte[][] finish(UUID id);
        void play(UUID id,byte[][] frames);
        default void signal(UUID id,int bars){}
        default void callAudio(UUID id,boolean microphoneMuted,boolean speakerMuted){}
        void clear();
    }
    public static volatile Backend backend;
    public static boolean ready(UUID id) {var b=backend;return b!=null && b.connected(id);}
    public static void stop(UUID id) {var b=backend;if(b!=null)b.stop(id);}
    private PhoneVoice() {}
}
