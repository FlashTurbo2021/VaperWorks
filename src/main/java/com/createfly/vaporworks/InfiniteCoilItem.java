package com.createfly.vaporworks;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

public final class InfiniteCoilItem extends Item {
    public InfiniteCoilItem(Properties properties) { super(properties.stacksTo(1)); }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        int remaining = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
            .copyTag().getInt("coil").orElse(100);
        tooltip.accept(Component.literal("Остаток: " + remaining + "% · гарика не бывает"));
        tooltip.accept(Component.literal("Снять: Shift+ПКМ по устройству с пустой второй рукой"));
    }
}
