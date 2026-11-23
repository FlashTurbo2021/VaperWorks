package com.createfly.vaporworks.client.mixin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import net.minecraft.client.sounds.*;
@Mixin(SoundManager.class)
public interface BoomboxSoundManagerAccessor {@Accessor("soundEngine") SoundEngine vaporworks$engine();}
