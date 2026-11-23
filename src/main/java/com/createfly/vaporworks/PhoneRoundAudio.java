package com.createfly.vaporworks;

import de.maxhenkel.voicechat.api.VoicechatClientApi;
import de.maxhenkel.voicechat.api.events.ClientSoundEvent;

/** Optional SVC bridge; no references to Minecraft client implementation classes. */
public final class PhoneRoundAudio {
    public static volatile VoicechatClientApi api;
    public static volatile java.util.function.Consumer<ClientSoundEvent> recorder;
    public static void sound(ClientSoundEvent event){var consumer=recorder;if(consumer!=null){event.cancel();consumer.accept(event);}}
    public static volatile java.util.function.Consumer<de.maxhenkel.voicechat.api.events.OpenALSoundEvent.Post> discListener;
    public static void disc(de.maxhenkel.voicechat.api.events.OpenALSoundEvent.Post e){var c=discListener;if(c!=null)c.accept(e);}
    private PhoneRoundAudio(){}
}
