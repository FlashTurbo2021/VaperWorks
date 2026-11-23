package com.createfly.vaporworks.client.mixin;
import java.util.Map;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import net.minecraft.client.sounds.*;
import net.minecraft.client.resources.sounds.SoundInstance;
@Mixin(SoundEngine.class)
public interface BoomboxSoundEngineAccessor {@Accessor("instanceToChannel") Map<SoundInstance,ChannelAccess.ChannelHandle> vaporworks$channels();}
