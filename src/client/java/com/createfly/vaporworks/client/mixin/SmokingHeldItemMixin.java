package com.createfly.vaporworks.client.mixin;

import com.createfly.vaporworks.SmokableItem;
import com.createfly.vaporworks.VaporDeviceItem;
import com.createfly.vaporworks.HookahHoseItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Rotate the item after vanilla places it in the player's hand. */
@Mixin(ItemInHandLayer.class)
public abstract class SmokingHeldItemMixin {
    @Inject(method = "submitArmWithItem", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
    private void vaporworks$turnHeldItem(ArmedEntityRenderState state,
        ItemStackRenderState itemState, ItemStack stack, HumanoidArm arm,
        PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo ci) {
        if (!(state instanceof AvatarRenderState avatar) || !avatar.isUsingItem
            || avatar.useItemHand == null) return;
        HumanoidArm usedArm = avatar.useItemHand == InteractionHand.MAIN_HAND
            ? avatar.mainArm : avatar.mainArm.getOpposite();
        if (arm != usedArm) return;
        float progress = Math.min(1f, Math.max(0f, avatar.ticksUsingItem) / 8f);
        progress = progress * progress * (3f - 2f * progress);
        if (stack.getItem() instanceof VaporDeviceItem || stack.getItem() instanceof HookahHoseItem) {
            Vector3f towardMouth = com.createfly.vaporworks.client.SmokingPose.direction(avatar);
            if (towardMouth == null || towardMouth.lengthSquared() < .0001f) return;
            // Leave clearance between the body/palm and the face. The old extra
            // 4px mouthward advance buried small disposables in both meshes.
            towardMouth.normalize();
            Quaternionf mouthRotation = new Quaternionf().rotationTo(
                new Vector3f(0, 1, 0), towardMouth);
            pose.rotate(new Quaternionf().slerp(mouthRotation, progress));
        } else if (stack.getItem() instanceof SmokableItem smokable && smokable.isSmoke()) {
            pose.rotateDegrees(Axis.XP, 80f * progress);
        }
    }
}
