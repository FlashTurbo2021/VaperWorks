package com.createfly.vaporworks.clientonly.mixin;
import com.createfly.vaporworks.clientonly.*;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public class HandMixin {
    @Inject(method="submitArmWithItem",at=@At("HEAD"))
    private void vaporworks$raise(PlayerRenderState state,FirstPersonHandsAndItemsRenderState hands,float dt,float pitch,InteractionHand hand,float swing,ItemStack stack,float equip,PoseStack pose,SubmitNodeCollector collector,int light,CallbackInfo ci){
        pose.pushPose();if(!ClientSmoke.drawing()||ClientSmoke.hand()!=hand)return;
        float rise=Math.min(1,(ClientSmoke.ticks()+dt)/8f);float side=hand==InteractionHand.MAIN_HAND?1:-1;
        pose.translate(-.15f*side*rise,.22f*rise,.18f*rise);pose.rotateDegrees(Axis.XP,-28*rise);pose.rotateDegrees(Axis.YP,12*side*rise);
    }
    @Inject(method="submitArmWithItem",at=@At("RETURN"))
    private void vaporworks$restore(PlayerRenderState state,FirstPersonHandsAndItemsRenderState hands,float dt,float pitch,InteractionHand hand,float swing,ItemStack stack,float equip,PoseStack pose,SubmitNodeCollector collector,int light,CallbackInfo ci){pose.popPose();}
}
