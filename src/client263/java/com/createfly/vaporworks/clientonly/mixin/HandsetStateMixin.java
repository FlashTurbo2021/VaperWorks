package com.createfly.vaporworks.clientonly.mixin;

import com.createfly.vaporworks.client.PhoneHandset;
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
    @Unique private PhoneHandset vaporworks$handsetModel;
    @Unique private float vaporworks$popUp;
    @Unique private boolean vaporworks$unfolded;

    @Override public PhoneHandset vaporworks$handsetModel() { return vaporworks$handsetModel; }
    @Override public float vaporworks$popUp() { return vaporworks$popUp; }
    @Override public boolean vaporworks$unfolded() { return vaporworks$unfolded; }
    @Override public void vaporworks$setHandsetModel(PhoneHandset model, float popUp, boolean unfolded) {
        vaporworks$handsetModel = model;
        vaporworks$popUp = popUp;
        vaporworks$unfolded = unfolded;
    }

    @Override public boolean vaporworks$hasHandset() { return vaporworks$handset; }
    @Override public void vaporworks$setHandset(boolean holding) { vaporworks$handset = holding; }
}
