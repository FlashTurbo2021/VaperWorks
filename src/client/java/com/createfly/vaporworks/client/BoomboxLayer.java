package com.createfly.vaporworks.client;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
public final class BoomboxLayer extends RenderLayer<AvatarRenderState,PlayerModel>{
 public BoomboxLayer(RenderLayerParent<AvatarRenderState,PlayerModel> parent){super(parent);}
 @Override public void submit(PoseStack pose,SubmitNodeCollector collector,int light,AvatarRenderState state,float yaw,float pitch){
  var item=((BoomboxRenderState)state).vaporworks$boombox();if(item.isEmpty()||state.isInvisible||state.isSpectator)return;
  pose.pushPose();getParentModel().body.translateAndRotate(pose);
  // A front and back strap loop rests on the same shoulder as the sideways speaker.
  BoomboxVisual.quad(pose,collector,-5.6f,-3.8f,-4.6f,8.5f,-2.7f,BoomboxVisual.strapColor(item),light);
  pose.pushPose();pose.rotateDegrees(com.mojang.math.Axis.YP,180);
  BoomboxVisual.quad(pose,collector,4.6f,-3.8f,5.6f,8.5f,-2.7f,BoomboxVisual.strapColor(item),light);pose.popPose();
  pose.translate(-.40,-.29,-.04);pose.scale(.62f,-.62f,-.62f);
  pose.rotateDegrees(com.mojang.math.Axis.YP,90);
  item.submit(pose,collector,light,OverlayTexture.NO_OVERLAY,0);pose.popPose();
 }
}
