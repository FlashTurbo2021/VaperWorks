package com.createfly.vaporworks.verification.mixin;
import com.createfly.vaporworks.clientonly.PerfVerification;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.DeltaTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(GameRenderer.class)
public class PerfFrameMixin {
    @Inject(method="render",at=@At("RETURN"))
    private void frame(DeltaTracker tracker, boolean renderLevel, CallbackInfo ci) { PerfVerification.frame(); }
}
