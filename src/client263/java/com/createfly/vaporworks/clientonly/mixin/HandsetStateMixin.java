package com.createfly.vaporworks.clientonly.mixin;

import com.createfly.vaporworks.clientonly.HandsetAvatarState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(AvatarRenderState.class)
abstract class HandsetStateMixin implements HandsetAvatarState {
    @Unique private boolean vaporworks$handset;
    @Unique private InteractionHand vaporworks$drawHand;
    @Unique private float vaporworks$drawTicks;

    @Override public InteractionHand vaporworks$drawHand() { return vaporworks$drawHand; }
    @Override public float vaporworks$drawTicks() { return vaporworks$drawTicks; }
    @Override public void vaporworks$setDraw(InteractionHand hand, float ticks) {
        vaporworks$drawHand = hand;
        vaporworks$drawTicks = ticks;
    }
    @Override public boolean vaporworks$hasHandset() { return vaporworks$handset; }
    @Override public void vaporworks$setHandset(boolean holding) { vaporworks$handset = holding; }
}
