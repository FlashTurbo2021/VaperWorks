package com.createfly.vaporworks.client.mixin;

import com.createfly.vaporworks.PhoneItem;
import com.createfly.vaporworks.RollingPaperItem;
import com.createfly.vaporworks.SmokableItem;
import com.createfly.vaporworks.TobaccoPouchItem;
import com.createfly.vaporworks.VaporDeviceItem;
import com.createfly.vaporworks.HookahHoseItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Small first-person motions layered over vanilla use poses. Only active while using our items. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class SmokingHandAnimationMixin {
    @Shadow
    private void renderPlayerHand(PoseStack pose, SubmitNodeCollector collector, int light,
        HumanoidArm arm, PlayerRenderState playerState) {
        throw new AssertionError();
    }

    @Shadow
    private void renderPlayerArm(PoseStack pose, SubmitNodeCollector collector, int light,
        float equip, float swing, HumanoidArm arm, PlayerRenderState playerState) {
        throw new AssertionError();
    }

    @Inject(method = "submitArmWithItem", at = @At("HEAD"))
    private void vaporworks$animateHand(PlayerRenderState playerState,
        FirstPersonHandsAndItemsRenderState handState, float partialTick, float pitch,
        InteractionHand hand, float swing, ItemStack stack, float equip,
        PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo ci) {
        pose.pushPose();
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || playerState.avatarRenderState == null
            || !playerState.avatarRenderState.isUsingItem
            || handState.useItemRemainingTicks <= 0) return;
        InteractionHand usedHand = playerState.avatarRenderState.useItemHand;
        ItemStack used = usedHand == InteractionHand.MAIN_HAND ? handState.mainHandItem : handState.offHandItem;
        float elapsed = (usedHand == InteractionHand.MAIN_HAND ? handState.mainHandUseDuration
            : handState.offHandUseDuration) - handState.useItemRemainingTicks + partialTick;
        float rise = Math.min(1f, Math.max(0f, elapsed) / 8f);
        rise = rise * rise * (3f - 2f * rise);
        HumanoidArm usedArm = usedHand == InteractionHand.MAIN_HAND
            ? playerState.avatarRenderState.mainArm
            : playerState.avatarRenderState.mainArm.getOpposite();

        if ((used.getItem() instanceof VaporDeviceItem || used.getItem() instanceof HookahHoseItem) && hand == usedHand) {
            float breath = (float) Math.sin(elapsed * .18f) * .012f;
            float side = usedArm == HumanoidArm.RIGHT ? -1f : 1f;
            pose.translate(.46f * side * rise, .32f * rise + breath, -.18f * rise);
            pose.rotate(new Quaternionf(new AxisAngle4f(-.22f * rise, 1, 0, 0)));
        } else if (used.getItem() instanceof SmokableItem smokable && hand == usedHand) {
            float sway = (float) Math.sin(elapsed * (smokable.isSmoke() ? .22f : .42f));
            float side = usedArm == HumanoidArm.RIGHT ? -1f : 1f;
            pose.translate(side * rise * (smokable.isSmoke() ? .43f : .28f),
                rise * (smokable.isSmoke() ? .35f : .25f),
                rise * (smokable.isSmoke() ? -.14f : -.1f));
            pose.rotate(new Quaternionf(new AxisAngle4f(rise * (smokable.isSmoke() ? -.18f : -.2f)
                + sway * .015f, 1, 0, 0)));
        } else if (used.getItem() instanceof RollingPaperItem
            && (hand == usedHand || hand == InteractionHand.OFF_HAND
                && client.player.getOffhandItem().getItem() instanceof TobaccoPouchItem)) {
            float direction = hand == InteractionHand.MAIN_HAND ? 1f : -1f;
            float knead = (float) Math.sin(elapsed * .85f) * rise;
            pose.translate(-direction * .1f * rise, .07f * rise + knead * .018f, -.13f * rise);
            pose.rotate(new Quaternionf(new AxisAngle4f(direction * knead * .055f, 0, 0, 1)));
        }

        // Vanilla renders the held item without the first-person arm. Draw that arm
        // using the same mouthward transform, so the device is visibly held during a puff.
        if (hand == usedHand && (used.getItem() instanceof SmokableItem
            || used.getItem() instanceof RollingPaperItem)) {
            HumanoidArm arm = hand == InteractionHand.MAIN_HAND
                ? playerState.avatarRenderState.mainArm
                : playerState.avatarRenderState.mainArm.getOpposite();
            pose.pushPose();
            if (used.getItem() instanceof RollingPaperItem) {
                renderPlayerArm(pose, collector, light, equip, swing, arm, playerState);
            } else {
                float side = arm == HumanoidArm.RIGHT ? 1f : -1f;
                // Anchor the palm to vanilla's held-item position. The empty-hand
                // renderer rolls the entire arm by 120 degrees, which makes the
                // raised right arm appear to enter from the left of the screen.
                pose.translate(.56f * side, -.58f - equip * .6f, -.72f);
                pose.rotateDegrees(Axis.ZP, side * (12f + 10f * rise));
                pose.rotateDegrees(Axis.XP, -12f - 8f * rise);
                // Undo the reset arm's wrist position (including vanilla's 0.1-rad
                // arm roll), rather than rotating around the shoulder.
                pose.translate(.4308f * side, -.6784f, 0);
                renderPlayerHand(pose, collector, light, arm, playerState);
            }
            pose.popPose();
        }
    }

    @Inject(method = "submitArmWithItem", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
    private void vaporworks$turnDeviceAtHand(PlayerRenderState playerState,
        FirstPersonHandsAndItemsRenderState handState, float partialTick, float pitch,
        InteractionHand hand, float swing, ItemStack stack, float equip,
        PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo ci) {
        if (stack.getItem() instanceof PhoneItem && playerState.avatarRenderState != null) {
            HumanoidArm phoneArm=hand==InteractionHand.MAIN_HAND ? playerState.avatarRenderState.mainArm
                : playerState.avatarRenderState.mainArm.getOpposite();
            float side=phoneArm==HumanoidArm.RIGHT?1f:-1f;
            // Bring the upright, camera-facing display inward and support its bottom edge.
            pose.translate(-.12f*side,.08f,-.10f);
            pose.pushPose();
            pose.translate(.17f*side,-.24f,.04f);
            pose.rotateDegrees(Axis.ZP,side*8f);
            pose.rotateDegrees(Axis.XP,-12f);
            pose.scale(.82f,.82f,.82f);
            pose.translate(.4308f*side,-.6784f,0);
            renderPlayerHand(pose,collector,light,phoneArm,playerState);
            pose.popPose();
            return;
        }
        if (playerState.avatarRenderState == null || !playerState.avatarRenderState.isUsingItem
            || playerState.avatarRenderState.useItemHand != hand
            || !(stack.getItem() instanceof VaporDeviceItem || stack.getItem() instanceof HookahHoseItem)) return;
        float elapsed = (hand == InteractionHand.MAIN_HAND ? handState.mainHandUseDuration
            : handState.offHandUseDuration) - handState.useItemRemainingTicks + partialTick;
        float progress = Math.min(1f, Math.max(0f, elapsed) / 8f);
        progress = progress * progress * (3f - 2f * progress);
        HumanoidArm arm = hand == InteractionHand.MAIN_HAND
            ? playerState.avatarRenderState.mainArm
            : playerState.avatarRenderState.mainArm.getOpposite();
        float side = arm == HumanoidArm.RIGHT ? 1f : -1f;
        // The JSON first-person transform rotates the model by Y=-60, Z=15.
        // Aim its resulting mouthpiece axis towards the camera instead of across it.
        Vector3f modelTop = new Vector3f(-.1294095f * side, .9659258f, -.2241439f);
        Vector3f towardLips = new Vector3f(-.365f * side, -.021f, .930f).normalize();
        Quaternionf mouthRotation = new Quaternionf().rotationTo(modelTop, towardLips);
        Quaternionf itemRotation = new Quaternionf().slerp(mouthRotation, progress);
        pose.rotate(itemRotation);

        // Draw the palm from the item's final origin, including the translation
        // in its JSON display transform. Drawing it at HEAD independently made
        // the device drift away when the mouthward rotation moved that offset.
        pose.pushPose();
        pose.translate(.0625f * side, -.0625f, -.125f);
        pose.rotate(new Quaternionf(itemRotation).conjugate());
        pose.translate(0, -.13f, .03f);
        pose.rotateDegrees(Axis.ZP, side * (12f + 10f * progress));
        pose.rotateDegrees(Axis.XP, -12f - 8f * progress);
        pose.scale(.82f, .82f, .82f);
        pose.translate(.4308f * side, -.6784f, 0);
        renderPlayerHand(pose, collector, light, arm, playerState);
        pose.popPose();
    }

    @Inject(method = "submitArmWithItem", at = @At("RETURN"))
    private void vaporworks$restoreHand(PlayerRenderState playerState,
        FirstPersonHandsAndItemsRenderState handState, float partialTick, float pitch,
        InteractionHand hand, float swing, ItemStack stack, float equip,
        PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo ci) {
        pose.popPose();
    }
}
