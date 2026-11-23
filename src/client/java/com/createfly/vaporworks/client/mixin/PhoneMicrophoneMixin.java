package com.createfly.vaporworks.client.mixin;

import com.createfly.vaporworks.client.PhoneClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Explicit phone recording/call activation is independent of proximity PTT, VAD and mute.
 * The server consumes these frames privately. Saved SVC preferences are never changed.
 * Disabling Voice Chat entirely still disables microphone access. */
@Pseudo
@Mixin(targets="de.maxhenkel.voicechat.voice.client.MicrophoneProcessor",remap=false)
public abstract class PhoneMicrophoneMixin {
    private static boolean phoneActive(){return PhoneClient.capture && !de.maxhenkel.voicechat.voice.client.ClientManager.getPlayerStateManager().isDisabled();}
    @Inject(method="shouldTransmitAudio",at=@At("HEAD"),cancellable=true,require=1)
    private void phoneTransmit(CallbackInfoReturnable<Boolean> cir){if(phoneActive())cir.setReturnValue(true);}
    @Inject(method="isMuted",at=@At("HEAD"),cancellable=true,require=1)
    private void phoneUnmute(CallbackInfoReturnable<Boolean> cir){if(phoneActive())cir.setReturnValue(false);}
    @Inject(method="isWhispering",at=@At("HEAD"),cancellable=true,require=1)
    private void phoneNormalVolume(CallbackInfoReturnable<Boolean> cir){if(phoneActive())cir.setReturnValue(false);}
}
