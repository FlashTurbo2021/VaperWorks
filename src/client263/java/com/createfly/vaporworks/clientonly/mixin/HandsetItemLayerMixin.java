package com.createfly.vaporworks.clientonly.mixin;

import com.createfly.vaporworks.client.PhoneCallView;
import com.createfly.vaporworks.clientonly.CallHandsetVisual;
import com.createfly.vaporworks.clientonly.HandsetAvatarState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.PlayerItemInHandLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerItemInHandLayer.class)
abstract class HandsetItemLayerMixin extends ItemInHandLayer<AvatarRenderState, PlayerModel> {
    protected HandsetItemLayerMixin(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Inject(method = "submitArmWithItem(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;"
            + "Lnet/minecraft/client/renderer/item/ItemStackRenderState;Lnet/minecraft/world/item/ItemStack;"
            + "Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;"
            + "Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V", at = @At("HEAD"), cancellable = true)
    private void vaporworks$holdPhone(AvatarRenderState state, ItemStackRenderState itemState, ItemStack stack,
            HumanoidArm arm, PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo ci) {
        var handset = (HandsetAvatarState) state;
        if (!handset.vaporworks$hasHandset()) return;
        if (arm == state.mainArm.getOpposite() && HandsetAvatarState.holdsPhone(state)) {
            pose.pushPose();
            getParentModel().translateToHand(state, arm, pose);
            CallHandsetVisual.submitInHand(pose, collector, light, arm, handset.vaporworks$handsetModel(), handset.vaporworks$popUp(), handset.vaporworks$unfolded());
            pose.popPose();
            ci.cancel();
        } else if (PhoneCallView.isPhoneItem(stack)) {
            ci.cancel();
        }
    }
}
