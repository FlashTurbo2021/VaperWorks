package com.createfly.vaporworks.clientonly;
import de.maxhenkel.voicechat.api.*;
import de.maxhenkel.voicechat.api.events.*;
public final class VoiceBridge implements VoicechatPlugin {
    public static volatile VoicechatClientApi api;
    @Override public String getPluginId(){return "vaporworks_client";}
    @Override public void registerEvents(EventRegistration events){
        events.registerEvent(ClientVoicechatInitializationEvent.class,e->api=e.getVoicechat());
        events.registerEvent(MergeClientSoundEvent.class,e->{
            short[] frame=BoomboxAudio.frame();if(frame!=null)e.mergeAudio(frame);
            short[] ring=RingtoneAudio.frame();if(ring!=null)e.mergeAudio(ring);
        });
    }
}
