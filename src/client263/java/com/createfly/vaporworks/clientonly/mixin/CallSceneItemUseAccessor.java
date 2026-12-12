package com.createfly.vaporworks.clientonly.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LivingEntity.class)
public interface CallSceneItemUseAccessor {
    @Accessor("useItem") void vaporworks$setUseItem(ItemStack stack);
    @Accessor("useItemRemaining") void vaporworks$setUseRemaining(int remaining);
    @Invoker("setLivingEntityFlag") void vaporworks$setUseFlag(int flag, boolean value);
}
