package com.createfly.vaporworks.effects.mixin;

import com.createfly.vaporworks.effects.RenamedItems;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Item.class)
public abstract class LocalUseAnimationMixin {
    @Inject(method = "getUseAnimation", at = @At("HEAD"), cancellable = true)
    private void vaporfx$animation(ItemStack stack, CallbackInfoReturnable<ItemUseAnimation> cir) {
        String id = RenamedItems.id(stack);
        if (id != null && (id.equals("empty_vessel") || id.startsWith("charged_vessel"))) cir.setReturnValue(ItemUseAnimation.TOOT_HORN);
    }
    @Inject(method = "getUseDuration", at = @At("HEAD"), cancellable = true)
    private void vaporfx$duration(ItemStack stack, LivingEntity user, CallbackInfoReturnable<Integer> cir) {
        String id = RenamedItems.id(stack);
        if (id != null && (id.equals("empty_vessel") || id.startsWith("charged_vessel"))) cir.setReturnValue(72000);
    }
}
