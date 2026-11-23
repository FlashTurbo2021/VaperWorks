package com.createfly.vaporworks;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

public final class TobaccoPouchItem extends Item {
    public TobaccoPouchItem(Properties properties) { super(properties.stacksTo(1)); }

    public static int portions(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
            .copyTag().getInt("portions").orElse(20);
    }

    public static void consumePortion(ItemStack stack) {
        int left = portions(stack) - 1;
        if (left <= 0) {
            stack.shrink(1);
        } else {
            CompoundTag data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            data.putInt("portions", left);
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.literal("Табака: " + portions(stack) + "/20"));
        tooltip.accept(Component.literal("Держите в левой руке при скручивании"));
    }
}
