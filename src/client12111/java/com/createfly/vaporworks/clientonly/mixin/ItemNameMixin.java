package com.createfly.vaporworks.clientonly.mixin;
import com.createfly.vaporworks.clientonly.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.locale.Language;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
/** Presentation only: keep the authoritative CUSTOM_NAME codec intact. */
@Mixin(ItemStack.class)
public class ItemNameMixin {
    @Inject(method="getHoverName",at=@At("HEAD"),cancellable=true)
    private void vaporworks$originalName(CallbackInfoReturnable<Component> ci){
        ItemStack stack=(ItemStack)(Object)this;var raw=stack.get(DataComponents.CUSTOM_NAME);if(raw==null)return;
        var device=Catalog.parse(raw.getString());if(device==null||!Catalog.acceptsBase(device.model(),BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()))return;
        var model=device.model();String id=model.id(),namespace=Catalog.external(model)?"vaporfx":"vaporworks";
        String key="item."+namespace+"."+id.substring(id.lastIndexOf(':')+1);
        ci.setReturnValue(Language.getInstance().has(key)?Component.translatable(key):Component.literal(model.label()));
    }
}
