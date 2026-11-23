package com.createfly.vaporworks.clientonly.mixin;
import com.createfly.vaporworks.clientonly.BoomboxVisual;
import net.minecraft.client.renderer.item.*;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(ItemModelResolver.class)
public class BoomboxItemResolverMixin {
 @Inject(method="updateForTopItem",at=@At("RETURN"))
 private void vaporworks$capture(ItemStackRenderState state,ItemStack stack,ItemDisplayContext context,Level level,ItemOwner owner,int seed,CallbackInfo ci){BoomboxVisual.capture(state,stack,owner);}
}
