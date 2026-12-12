package com.createfly.vaporworks.clientonly.mixin;
import com.createfly.vaporworks.clientonly.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(PlayerModel.class)
public class PlayerPoseMixin {
    @Inject(method="setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V",at=@At("RETURN"))
    private void vaporworks$pose(AvatarRenderState state,CallbackInfo ci){
        var model=(PlayerModel)(Object)this;
        if (((HandsetAvatarState) state).vaporworks$hasHandset() && !state.isFallFlying
                && !state.hasPose(net.minecraft.world.entity.Pose.SLEEPING)) {
            var left = model.leftArm;
            left.xRot = left.xRot * .20f - 1.20f;
            left.yRot = left.yRot * .20f + .24f;
            left.zRot = left.zRot * .28f - .14f;
        }
        var mc=Minecraft.getInstance();if(mc.level==null||!(mc.level.getEntity(state.id) instanceof Player p)||!ClientSmoke.drawing(p.getUUID()))return;
        var hand=ClientSmoke.hand(p.getUUID());var arm=hand==InteractionHand.MAIN_HAND?state.mainArm:state.mainArm.getOpposite();
        var limb=arm==HumanoidArm.RIGHT?model.rightArm:model.leftArm;
        float rise=Math.min(1,ClientSmoke.ticks(p.getUUID())/8f),side=arm==HumanoidArm.RIGHT?1:-1;
        rise=rise*rise*(3-2*rise);
        limb.xRot=limb.xRot*(1-rise)+(model.head.xRot-1.65f)*rise;limb.yRot=limb.yRot*(1-rise)+(model.head.yRot-side*.55f)*rise;limb.zRot=limb.zRot*(1-rise)+side*.08f*rise;SmokingPose.update(state,model.head,limb,side);
        // In 1.21.11 sleeves are arm children: they inherit this rotation.
        // Copying arm angles into the sleeve rotates the outer/3D layer twice.
    }
}
