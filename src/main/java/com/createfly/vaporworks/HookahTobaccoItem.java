package com.createfly.vaporworks;

import net.minecraft.world.item.Item;

public final class HookahTobaccoItem extends Item {
    private final String flavor;
    private final int color;

    public HookahTobaccoItem(Properties properties, String flavor, int color) {
        super(properties);
        this.flavor = flavor;
        this.color = color;
    }

    public String flavor() { return flavor; }
    public int color() { return color; }
}
