package com.createfly.vaporworks.client.mixin;

import com.createfly.vaporworks.client.PhoneScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Uses SDL relative movement directly; the Minecraft camera receives no input. */
@Mixin(MouseHandler.class)
public abstract class PhoneDoomMouseMixin {
    @Inject(method="onMove",at=@At("HEAD"),cancellable=true)
    private void phoneDoomMotion(long window,double x,double y,double dx,double dy,CallbackInfo ci){
        var client=Minecraft.getInstance();
        if(window==client.getWindow().handle()&&client.gui.screen() instanceof PhoneScreen phone&&phone.doomMouseCaptured()){
            if(client.getWindow().isFocused())phone.doomMouseMotion(dx);
            ci.cancel();
        }
    }
}
