package com.createfly.vaporworks.clientonly;

/** Render-only state; never changes the player's equipment or inventory. */
public interface HandsetAvatarState {
    boolean vaporworks$hasHandset();
    void vaporworks$setHandset(boolean holding);
}
