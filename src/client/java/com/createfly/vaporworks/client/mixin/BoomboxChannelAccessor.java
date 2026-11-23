package com.createfly.vaporworks.client.mixin;
import com.mojang.blaze3d.audio.Channel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
@Mixin(Channel.class)
public interface BoomboxChannelAccessor {
 @Accessor("source") int vaporworks$source();
}
