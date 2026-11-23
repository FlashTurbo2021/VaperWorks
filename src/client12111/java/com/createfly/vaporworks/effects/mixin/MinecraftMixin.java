package com.createfly.vaporworks.effects.mixin;

import com.createfly.vaporworks.effects.ClientUse;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void vaporfx$localUse(CallbackInfo ci) {
        if (ClientUse.intercept((Minecraft)(Object)this)) ci.cancel();
    }
}
