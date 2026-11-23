package com.createfly.vaporworks;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/** One creative-only bottle that can supply any registered flavor forever. */
public final class InfiniteJuiceItem extends JuiceItem {
    public InfiniteJuiceItem(Properties properties) {
        super(properties, "fog", 2.8f, 1);
    }

    @Override
    public String flavor(ItemStack stack) {
        CompoundTag data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        String chosen = data.getString("flavor").orElse("fog");
        for (String available : Vaporworks.FLAVORS)
            if (available.equals(chosen)) return chosen;
        return "fog";
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide()) {
            ItemStack stack = player.getItemInHand(hand);
            String current = flavor(stack);
            int index = Vaporworks.FLAVORS.indexOf(current);
            String next = Vaporworks.FLAVORS.get((index + 1) % Vaporworks.FLAVORS.size());
            CompoundTag data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            data.putString("flavor", next);
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
            player.sendSystemMessage(Component.literal("Вечная банка: " + next));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.literal("Крепость: 0 мг/мл · бесконечный объём"));
        tooltip.accept(Component.literal("Выбранная жидкость: " + flavor(stack)));
        tooltip.accept(Component.literal("ПКМ: сменить вкус · не расходуется"));
    }
}
