package com.createfly.vaporworks.effects.mixin;

import com.createfly.vaporworks.effects.ClientUse;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A cosmetic draw must not slow movement or prevent sprinting. */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
    @Inject(method = "isSlowDueToUsingItem", at = @At("HEAD"), cancellable = true)
    private void vaporfx$noSprintPenalty(CallbackInfoReturnable<Boolean> cir) {
        if (ClientUse.isDrawing(((LocalPlayer)(Object)this).getUseItem())) cir.setReturnValue(false);
    }
    @Inject(method = "itemUseSpeedMultiplier", at = @At("HEAD"), cancellable = true)
    private void vaporfx$noSpeedPenalty(CallbackInfoReturnable<Float> cir) {
        if (ClientUse.isDrawing(((LocalPlayer)(Object)this).getUseItem())) cir.setReturnValue(1.0f);
    }
}
