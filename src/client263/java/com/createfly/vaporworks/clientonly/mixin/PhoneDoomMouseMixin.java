package com.createfly.vaporworks.clientonly.mixin;

import com.createfly.vaporworks.client.PhoneScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Route relative motion to the phone's DOOM process while its mouse is captured. */
@Mixin(MouseHandler.class)
public abstract class PhoneDoomMouseMixin {
    @Shadow private double xpos;
    @Shadow private double ypos;
    @Shadow private boolean ignoreFirstMove;

    @Inject(method = "onMove", at = @At("HEAD"), cancellable = true)
    private void vaporworks$phoneMotion(long window, double x, double y, double dx, double dy, CallbackInfo ci) {
        var mc = Minecraft.getInstance();
        if (window != mc.getWindow().handle() || !(mc.gui.screen() instanceof PhoneScreen phone)
                || !phone.doomMouseCaptured()) return;
        if (ignoreFirstMove) ignoreFirstMove = false;
        else if (mc.isWindowActive()) phone.doomMouseMotion(dx);
        xpos = x;
        ypos = y;
        ci.cancel();
    }
}
