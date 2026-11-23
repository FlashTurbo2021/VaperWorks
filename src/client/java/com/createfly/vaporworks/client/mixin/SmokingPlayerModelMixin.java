package com.createfly.vaporworks.client.mixin;

import com.createfly.vaporworks.RollingPaperItem;
import com.createfly.vaporworks.SmokableItem;
import com.createfly.vaporworks.VaporDeviceItem;
import com.createfly.vaporworks.HookahHoseItem;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Raise the actual player arm and held item to the face in third person. */
@Mixin(PlayerModel.class)
public abstract class SmokingPlayerModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("RETURN"))
    private void vaporworks$poseSmokingArm(AvatarRenderState state, CallbackInfo ci) {
        if (!state.isUsingItem || state.useItemHand == null) return;
        HumanoidArm arm = state.useItemHand == InteractionHand.MAIN_HAND
            ? state.mainArm : state.mainArm.getOpposite();
        ItemStack stack = state.getUseItemStackForArm(arm);
        Item item = stack.getItem();
        if (!(item instanceof VaporDeviceItem) && !(item instanceof HookahHoseItem) && !(item instanceof SmokableItem)
            && !(item instanceof RollingPaperItem)) return;

        PlayerModel model = (PlayerModel) (Object) this;
        ModelPart limb = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        float progress = Math.min(1f, Math.max(0f, state.ticksUsingItem) / 8f);
        progress = progress * progress * (3f - 2f * progress);
        float side = arm == HumanoidArm.RIGHT ? 1f : -1f;
        float lift = item instanceof RollingPaperItem ? -1.05f : -1.65f;
        limb.xRot = limb.xRot * (1f - progress) + (model.head.xRot + lift) * progress;
        limb.yRot = limb.yRot * (1f - progress) + (model.head.yRot - side * .55f) * progress;
        limb.zRot = limb.zRot * (1f - progress) + side * .08f * progress;
        com.createfly.vaporworks.client.SmokingPose.update(state, model.head, limb, side);
        // In 26.3 the sleeve is a child of the arm, not a sibling. It inherits
        // this pose, including any mesh attached by 3D Skin Layers. Copying the
        // arm angles into the sleeve would apply the smoking rotation twice.
    }
}
