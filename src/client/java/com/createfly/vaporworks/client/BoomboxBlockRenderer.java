package com.createfly.vaporworks.client;
import com.createfly.vaporworks.*;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.item.*;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
public final class BoomboxBlockRenderer implements BlockEntityRenderer<BoomboxBlockEntity,BoomboxBlockRenderer.State> {
 private final ItemModelResolver resolver;
 public BoomboxBlockRenderer(BlockEntityRendererProvider.Context c){resolver=c.itemModelResolver();}
 public State createRenderState(){return new State();}
 public void extractRenderState(BoomboxBlockEntity b,State s,float delta,Vec3 camera,ModelFeatureRenderer.CrumblingOverlay overlay){BlockEntityRenderState.extractBase(b,s,overlay);s.angle=b.getBlockState().getValue(BoomboxBlock.FACING).toYRot();resolver.updateForTopItem(s.item,b.box,ItemDisplayContext.FIXED,b.getLevel(),null,0);}
 public void submit(State s,PoseStack p,SubmitNodeCollector out,CameraRenderState camera){p.pushPose();p.translate(.5,6.5/16,.5);p.rotateDegrees(com.mojang.math.Axis.YP,180-s.angle);s.item.submit(p,out,s.lightCoords,net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,0);p.popPose();}
 public static final class State extends BlockEntityRenderState {final ItemStackRenderState item=new ItemStackRenderState();float angle;}
}
