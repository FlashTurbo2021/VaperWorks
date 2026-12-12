package com.createfly.vaporworks.clientonly.mixin;
import com.createfly.vaporworks.clientonly.*;
import net.minecraft.client.Minecraft;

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
        var level=Minecraft.getInstance().level;
        if (!(state instanceof AvatarRenderState avatar)) return;
        var device=ClientMod.device(stack);
        if(device==null)return;
        var hand=arm==avatar.mainArm?InteractionHand.MAIN_HAND:InteractionHand.OFF_HAND;
        var draw = (HandsetAvatarState) avatar;
        if (draw.vaporworks$drawHand() == hand)
            vaporworks$adjustSmokingPose(avatar, device, pose, draw.vaporworks$drawTicks());
        if (device.model().kind().equals("hose") && level != null
                && level.getEntity(avatar.id) instanceof net.minecraft.world.entity.player.Player player)
            HookahHoses.captureAvatarMouthpiece(player, hand, pose);
    }

    @org.spongepowered.asm.mixin.Unique
    private static void vaporworks$adjustSmokingPose(AvatarRenderState avatar,Catalog.Device device,PoseStack pose,float ticks){
        float progress = Math.min(1f, Math.max(0f, ticks) / 8f);
        progress = progress * progress * (3f - 2f * progress);
        if (device.model().kind().equals("emitter") || device.model().kind().equals("hose")) {
            Vector3f towardMouth = SmokingPose.direction(avatar);
            if (towardMouth == null || towardMouth.lengthSquared() < .0001f) return;
            // Leave clearance between the body/palm and the face. The old extra
            // 4px mouthward advance buried small disposables in both meshes.
            towardMouth.normalize();
            Quaternionf mouthRotation = new Quaternionf().rotationTo(
                new Vector3f(0, 1, 0), towardMouth);
            pose.rotate(new Quaternionf().slerp(mouthRotation, progress));
        } else if (device.model().kind().equals("effect_stick")) {
            pose.rotate(Axis.XP.rotationDegrees(80f * progress));
        }
    }
}
