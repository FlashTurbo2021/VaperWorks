package com.createfly.vaporworks.clientonly.mixin;

import com.createfly.vaporworks.client.PhoneHandMode;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
abstract class PhoneHandKeysMixin {
    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void vaporworks$handsetKeys(long window, int action, KeyEvent event, CallbackInfo callback) {
        if (PhoneHandMode.key(action, event)) callback.cancel();
    }
}
