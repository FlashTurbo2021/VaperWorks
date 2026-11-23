package com.createfly.vaporworks.effects.mixin;

import com.createfly.vaporworks.effects.RenamedItems;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ItemModelResolver.class)
public abstract class ItemModelResolverMixin {
    // Prepare the visual copy before RPF wraps appendItemLayers and selects a model.
    @ModifyVariable(method = {"updateForTopItem", "appendItemLayers"}, at = @At("HEAD"), argsOnly = true)
    private ItemStack vaporfx$renderRenamed(ItemStack stack) { return RenamedItems.forRender(stack); }
}
