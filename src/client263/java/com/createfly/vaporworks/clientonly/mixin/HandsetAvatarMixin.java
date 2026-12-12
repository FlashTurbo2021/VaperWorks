package com.createfly.vaporworks.clientonly.mixin;

import com.createfly.vaporworks.client.PhoneCallView;
import com.createfly.vaporworks.clientonly.HandsetAvatarState;
import com.createfly.vaporworks.clientonly.ClientSmoke;
import com.createfly.vaporworks.clientonly.CallHandsetVisual;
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
        var phone = (HandsetAvatarState) state;
        boolean holding = avatar instanceof Player p && PhoneCallView.holdingHandset(p);
        phone.vaporworks$setHandset(holding);
        if (holding && avatar instanceof Player player) {
            phone.vaporworks$setHandsetModel(PhoneCallView.handset(player),
                    CallHandsetVisual.extensionFor(player), CallHandsetVisual.unfoldedFor(player));
        }
        var uuid = avatar.getUUID();
        boolean drawing = ClientSmoke.drawing(uuid);
        phone.vaporworks$setDraw(drawing ? ClientSmoke.hand(uuid) : null,
                drawing ? ClientSmoke.ticks(uuid) + delta : 0);
    }
}
