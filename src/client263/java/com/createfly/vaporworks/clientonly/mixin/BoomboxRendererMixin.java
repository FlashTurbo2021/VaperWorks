package com.createfly.vaporworks.clientonly.mixin;

import com.createfly.vaporworks.clientonly.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.item.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(AvatarRenderer.class)
public abstract class BoomboxRendererMixin extends LivingEntityRenderer<Avatar,AvatarRenderState,PlayerModel> {
 protected BoomboxRendererMixin(EntityRendererProvider.Context context){super(context,null,0);}
 @Unique private ItemModelResolver vaporworks$resolver;
 @Inject(method="<init>",at=@At("RETURN"))
 private void vaporworks$layer(EntityRendererProvider.Context context,boolean slim,CallbackInfo ci){vaporworks$resolver=context.getItemModelResolver();addLayer(new BoomboxLayer((AvatarRenderer<?>)(Object)this));}
 @Inject(method="extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",at=@At("RETURN"))
 private void vaporworks$extract(Avatar entity,AvatarRenderState state,float delta,CallbackInfo ci){
  var item=((BoomboxRenderState)state).vaporworks$boombox();item.clear();
  var stack=BoomboxCarry.stack(entity);if(!stack.isEmpty())vaporworks$resolver.updateForLiving(item,stack,ItemDisplayContext.FIXED,entity);
 }
}
