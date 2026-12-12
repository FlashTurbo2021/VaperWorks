package com.createfly.vaporworks.clientonly.mixin;

import com.createfly.vaporworks.clientonly.HandsetAvatarState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(AvatarRenderState.class)
abstract class HandsetStateMixin implements HandsetAvatarState {
    @Unique private boolean vaporworks$handset;
    @Override public boolean vaporworks$hasHandset() { return vaporworks$handset; }
    @Override public void vaporworks$setHandset(boolean holding) { vaporworks$handset = holding; }
}
