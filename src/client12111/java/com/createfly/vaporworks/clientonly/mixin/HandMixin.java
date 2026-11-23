package com.createfly.vaporworks.clientonly.mixin;
import com.createfly.vaporworks.clientonly.*;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(ItemInHandRenderer.class)
public abstract class HandMixin {
    @org.spongepowered.asm.mixin.Shadow private void renderPlayerArm(PoseStack pose,SubmitNodeCollector collector,int light,float equip,float swing,net.minecraft.world.entity.HumanoidArm arm){throw new AssertionError();}
    @Inject(method="renderArmWithItem",at=@At("HEAD"))
    private void vaporworks$raise(AbstractClientPlayer player,float dt,float pitch,InteractionHand hand,float swing,ItemStack stack,float equip,PoseStack pose,SubmitNodeCollector collector,int light,CallbackInfo ci){
        pose.pushPose();if(!ClientSmoke.drawing()||ClientSmoke.hand()!=hand)return;
        float elapsed=ClientSmoke.ticks()+dt,rise=Math.min(1,elapsed/8f);rise=rise*rise*(3-2*rise);
        var arm=hand==InteractionHand.MAIN_HAND?player.getMainArm():player.getMainArm().getOpposite();float side=arm==net.minecraft.world.entity.HumanoidArm.RIGHT?-1:1;
        var device=ClientMod.device(stack);boolean effect_stick=device!=null&&device.model().kind().equals("effect_stick");
        pose.translate((effect_stick?.43f:.46f)*side*rise,(effect_stick?.35f:.32f)*rise+(float)Math.sin(elapsed*.18f)*.012f,(effect_stick?-.14f:-.18f)*rise);
        pose.mulPose(Axis.XP.rotation((effect_stick?-.18f:-.22f)*rise));

    }
    @Inject(method="renderArmWithItem",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V"))
    private void vaporworks$mouth(AbstractClientPlayer player,float dt,float pitch,InteractionHand hand,float swing,ItemStack stack,float equip,PoseStack pose,SubmitNodeCollector collector,int light,CallbackInfo ci){
        var device=ClientMod.device(stack);
        if(device==null)return;
        boolean hose=device.model().kind().equals("hose");
        float side=(hand==InteractionHand.MAIN_HAND?player.getMainArm():player.getMainArm().getOpposite())==net.minecraft.world.entity.HumanoidArm.RIGHT?1:-1;
        if(!ClientSmoke.drawing()||ClientSmoke.hand()!=hand){
            if(hose)HookahHoses.captureMouthpiece(hand,side,pose);
            return;
        }
        float rise=Math.min(1,(ClientSmoke.ticks()+dt)/8f);rise=rise*rise*(3-2*rise);
        if(device.model().kind().equals("effect_stick"))return;
        var rotation=new org.joml.Quaternionf().rotationTo(new org.joml.Vector3f(-.1294095f*side,.9659258f,-.2241439f),new org.joml.Vector3f(-.365f*side,-.021f,.930f).normalize());
        var itemRotation=new org.joml.Quaternionf().slerp(rotation,rise);pose.mulPose(itemRotation);
        if(hose)HookahHoses.captureMouthpiece(hand,side,pose);
        pose.pushPose();pose.translate(.0625f*side,-.0625f,-.125f);pose.mulPose(new org.joml.Quaternionf(itemRotation).conjugate());pose.translate(0,-.13f,.03f);pose.mulPose(Axis.ZP.rotationDegrees(side*(12+10*rise)));pose.mulPose(Axis.XP.rotationDegrees(-12-8*rise));pose.scale(.82f,.82f,.82f);pose.translate(.4308f*side,-.6784f,0);
        var renderer=net.minecraft.client.Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player);
        if(renderer instanceof net.minecraft.client.renderer.entity.player.AvatarRenderer avatar){if(side>0)avatar.renderRightHand(pose,collector,light,player.getSkin().body().texturePath(),player.isModelPartShown(net.minecraft.world.entity.player.PlayerModelPart.RIGHT_SLEEVE));else avatar.renderLeftHand(pose,collector,light,player.getSkin().body().texturePath(),player.isModelPartShown(net.minecraft.world.entity.player.PlayerModelPart.LEFT_SLEEVE));}pose.popPose();
    }
    @Inject(method="renderArmWithItem",at=@At("RETURN"))
    private void vaporworks$restore(AbstractClientPlayer player,float dt,float pitch,InteractionHand hand,float swing,ItemStack stack,float equip,PoseStack pose,SubmitNodeCollector collector,int light,CallbackInfo ci){pose.popPose();}
}
