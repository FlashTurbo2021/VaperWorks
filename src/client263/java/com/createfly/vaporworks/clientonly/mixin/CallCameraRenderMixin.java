package com.createfly.vaporworks.clientonly.mixin;

import com.createfly.vaporworks.client.PhoneCallView;
import com.createfly.vaporworks.client.PhoneHandDisplay;
import com.createfly.vaporworks.client.PhoneWorldPhoto;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class CallCameraRenderMixin {
    @Inject(method = "close", at = @At("HEAD"))
    private void vaporworks$closePhoneDisplay(CallbackInfo ci) {
        PhoneHandDisplay.close();
    }

    @Inject(method = "renderLevel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GameRenderer;render3dHud(Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lnet/minecraft/client/renderer/state/level/PlayerRenderState;Lnet/minecraft/client/renderer/state/OptionsRenderState;Z)V"))
    private void vaporworks$captureCallCamera(CallbackInfo ci) {
        PhoneWorldPhoto.captureWorld();
        PhoneCallView.captureCamera();
        PhoneHandDisplay.render();
        PhoneCallView.bindHandsetDisplay();
    }
}
