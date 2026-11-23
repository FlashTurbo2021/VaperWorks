package com.createfly.vaporworks.clientonly.mixin;
import com.createfly.vaporworks.clientonly.ClientMod;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
@Mixin(ItemModelResolver.class)
public class ItemModelMixin {
    @ModifyVariable(method="appendItemLayers",at=@At("HEAD"),argsOnly=true)
    private ItemStack vaporworks$model(ItemStack original){
        var d=ClientMod.device(original);if(d==null)return original;
        ItemStack visual=original.copy();visual.set(DataComponents.ITEM_MODEL,Identifier.fromNamespaceAndPath("vaporworks",d.model().id()));return visual;
    }
}
