package com.createfly.vaporworks.clientonly;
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
  BoomboxVisual.strap(pose,collector,BoomboxVisual.strapColor(item),light);
  pose.translate(-.40,-.29,-.04);pose.scale(.62f,-.62f,-.62f);
  pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(90));
  item.submit(pose,collector,light,OverlayTexture.NO_OVERLAY,0);pose.popPose();
 }
}
