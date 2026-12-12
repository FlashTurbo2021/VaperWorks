package com.createfly.vaporworks.clientonly.mixin;

import com.createfly.vaporworks.client.PhoneCallView;
import com.createfly.vaporworks.clientonly.HandsetAvatarState;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AvatarRenderer.class)
abstract class HandsetAvatarMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("RETURN"))
    private void vaporworks$markHandset(Avatar avatar, AvatarRenderState state, float delta, CallbackInfo ci) {
        ((HandsetAvatarState) state).vaporworks$setHandset(avatar instanceof Player p && PhoneCallView.holdingHandset(p));
    }
}
