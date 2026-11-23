package com.createfly.vaporworks.effects.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Remote cosmetic use has no Minecraft server-side use flag to replicate. */
@Mixin(LivingEntity.class)
public interface LivingUseAccess {
    @Invoker("setLivingEntityFlag") void vaporfx$useFlag(int mask, boolean value);
}
