package com.createfly.vaporworks.clientonly;

import com.createfly.vaporworks.client.PhoneHandset;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;

/** Render-only state; never changes the player's equipment or inventory. */
public interface HandsetAvatarState {
    PhoneHandset vaporworks$handsetModel();
    float vaporworks$popUp();
    boolean vaporworks$unfolded();
    void vaporworks$setHandsetModel(PhoneHandset model, float popUp, boolean unfolded);
    boolean vaporworks$hasHandset();
    void vaporworks$setHandset(boolean holding);
    InteractionHand vaporworks$drawHand();
    float vaporworks$drawTicks();
    void vaporworks$setDraw(InteractionHand hand, float ticks);

    static boolean holdsPhone(AvatarRenderState state) {
        var phone = (HandsetAvatarState) state;
        if (!phone.vaporworks$hasHandset()) return false;
        HumanoidArm holdingArm = state.mainArm.getOpposite();
        if (phone.vaporworks$drawHand() != null && phone.vaporworks$drawHand().asArm(state.mainArm) == holdingArm)
            return false;
        if (state.currentSwing != null && state.currentSwing.hand().asArm(state.mainArm) == holdingArm)
            return false;
        if (!state.isUsingItem) return true;
        var activeArm = state.useItemHand.asArm(state.mainArm);
        return activeArm != holdingArm && !state.getArmPose(activeArm).isTwoHanded();
    }
}
