package com.createfly.vaporworks.clientonly.mixin;
import com.createfly.vaporworks.clientonly.BoomboxVisual;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(ItemStackRenderState.class)
public class BoomboxItemVisualMixin {
 @Shadow ItemDisplayContext displayContext;
 @Inject(method="clear",at=@At("HEAD")) private void vaporworks$clear(CallbackInfo ci){BoomboxVisual.clear((ItemStackRenderState)(Object)this);}
 @Inject(method="submit",at=@At("RETURN")) private void vaporworks$display(PoseStack pose,SubmitNodeCollector out,int light,int overlay,int outline,CallbackInfo ci){BoomboxVisual.submit((ItemStackRenderState)(Object)this,displayContext,pose,out,light);}
}
