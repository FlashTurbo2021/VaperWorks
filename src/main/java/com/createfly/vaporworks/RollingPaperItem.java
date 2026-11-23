package com.createfly.vaporworks;

import net.minecraft.network.chat.Component;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

public final class RollingPaperItem extends Item {
    public RollingPaperItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack pouch = player.getOffhandItem();
        if (hand != InteractionHand.MAIN_HAND || !(pouch.getItem() instanceof TobaccoPouchItem)
            || TobaccoPouchItem.portions(pouch) < 1) {
            if (!level.isClientSide()) player.sendSystemMessage(Component.literal("Возьмите бумагу в правую руку, пачку табака — в левую"));
            return InteractionResult.FAIL;
        }
        player.startUsingItem(hand);
        return InteractionResult.SUCCESS;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) { return 30; }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) { return ItemUseAnimation.BRUSH; }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (!(user instanceof Player player) || level.isClientSide()) return stack;
        ItemStack pouch = player.getOffhandItem();
        if (!(pouch.getItem() instanceof TobaccoPouchItem) || TobaccoPouchItem.portions(pouch) < 1) return stack;
        TobaccoPouchItem.consumePortion(pouch);
        stack.shrink(1);
        ItemStack cigarette = new ItemStack(Vaporworks.HAND_ROLLED_CIGARETTE);
        if (!player.addItem(cigarette)) player.drop(cigarette, false, Prediction.SERVER_ONLY);
        player.sendSystemMessage(Component.literal("Самокрутка готова"));
        return stack;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.literal("Бумага справа, табак слева; держать ПКМ 1,5 с"));
        tooltip.accept(Component.literal("Одна порция табака = одна самокрутка"));
    }
}
