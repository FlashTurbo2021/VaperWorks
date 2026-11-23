package com.createfly.vaporworks.verification.mixin;
import com.createfly.vaporworks.clientonly.GameVerification;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.DeltaTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
/** Capture after rendering: Vulkan starts a fresh render pass before client ticks. Test fixture only. */
@Mixin(GameRenderer.class)
public class GameCaptureMixin {
    @Inject(method="render",at=@At("RETURN"))
    private void capture(DeltaTracker tracker,boolean renderLevel,CallbackInfo ci){GameVerification.captureFrame();com.createfly.vaporworks.clientonly.LaptopVerification.captureFrame();com.createfly.vaporworks.clientonly.BrowserVerification.captureFrame();com.createfly.vaporworks.clientonly.MusicVerification.captureFrame();com.createfly.vaporworks.clientonly.CallVerification.captureFrame();com.createfly.vaporworks.clientonly.PhoneVerification.captureFrame();}
}
