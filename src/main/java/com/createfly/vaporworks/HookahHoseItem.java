package com.createfly.vaporworks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;

public final class HookahHoseItem extends Item {
    private static final int USE_TICKS = 72000;
    public static final int MAX_RANGE = 6;
    public HookahHoseItem(Properties properties) { super(properties.stacksTo(1)); }

    public InteractionResult bind(Level level, Player player, ItemStack stack, HookahBlockEntity hookah) {
        if (!level.isClientSide()) {
            CompoundTag tag = new CompoundTag();
            tag.putLong("hookah_pos", hookah.getBlockPos().asLong());
            tag.putString("hookah_dimension", level.dimension().identifier().toString());
            tag.putString("hookah_id", hookah.connectionId());
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
            if (player instanceof ServerPlayer serverPlayer)
                serverPlayer.sendOverlayMessage(Component.translatable("hookah.vaporworks.connected", MAX_RANGE));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getPlayer() != null && context.getLevel().getBlockEntity(context.getClickedPos()) instanceof HookahBlockEntity hookah)
            return bind(context.getLevel(), context.getPlayer(), context.getItemInHand(), hookah);
        return InteractionResult.PASS;
    }

    private HookahBlockEntity connected(Level level, Player player, ItemStack stack) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (!tag.contains("hookah_pos") || !level.dimension().identifier().toString()
            .equals(tag.getString("hookah_dimension").orElse(""))) return null;
        BlockPos pos = BlockPos.of(tag.getLong("hookah_pos").orElse(0L));
        if (player.distanceToSqr(Vec3.atCenterOf(pos)) > MAX_RANGE * MAX_RANGE || !level.hasChunkAt(pos)) return null;
        if (level.getBlockEntity(pos) instanceof HookahBlockEntity hookah
            && hookah.connectionId().equals(tag.getString("hookah_id").orElse(""))) return hookah;
        return null;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide()) {
            HookahBlockEntity hookah = connected(level, player, player.getItemInHand(hand));
            if (hookah == null) return problem(player, "disconnected");
            if (player.isShiftKeyDown()) {
                if (!hookah.purge((ServerPlayer) player)) hookah.status((ServerPlayer) player);
                return InteractionResult.SUCCESS;
            }
            String issue = hookah.session().problem();
            if (!issue.isEmpty()) return problem(player, "need_" + issue);
            level.playSound(null, player.blockPosition(), VaporSounds.INHALE, SoundSource.PLAYERS, .4f, .65f);
        }
        if (!player.isShiftKeyDown()) player.startUsingItem(hand);
        return InteractionResult.SUCCESS;
    }

    private InteractionResult problem(Player player, String key) {
        if (player instanceof ServerPlayer serverPlayer)
            serverPlayer.sendOverlayMessage(Component.translatable("hookah.vaporworks." + key));
        return InteractionResult.FAIL;
    }

    @Override public int getUseDuration(ItemStack stack, LivingEntity user) { return USE_TICKS; }
    @Override public ItemUseAnimation getUseAnimation(ItemStack stack) { return ItemUseAnimation.NONE; }
    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        int held = USE_TICKS - remaining;
        if (held >= 100) { user.releaseUsingItem(); return; }
        if (level.isClientSide() || !(user instanceof ServerPlayer player)) return;
        if(held>=80){RespiratoryState.cough(player);player.releaseUsingItem();return;}
        HookahBlockEntity hookah = connected(level, player, stack);
        if (hookah == null || !hookah.session().problem().isEmpty()) player.stopUsingItem();
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity user, int remaining) {
        if (!level.isClientSide() && user instanceof ServerPlayer player) {
            HookahBlockEntity hookah = connected(level, player, stack);
            if (hookah != null && hookah.puff(player, Math.clamp(USE_TICKS - remaining, 0, 100)))
                player.getCooldowns().addCooldown(stack, 12);
        }
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (tag.contains("hookah_pos")) {
            BlockPos pos = BlockPos.of(tag.getLong("hookah_pos").orElse(0L));
            tooltip.accept(Component.translatable("tooltip.vaporworks.hose_bound", pos.getX(), pos.getY(), pos.getZ(), MAX_RANGE));
        }
    }
}
