package com.createfly.vaporworks;

import net.minecraft.network.chat.Component;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.util.Prediction;

import java.util.function.Consumer;

/** Consumable cigarettes, hand rolls and smoke-free snus portions. */
public final class SmokableItem extends Item {
    private static final int USE_TICKS = 72000;
    private static final int CIGARETTE_BURN_TICKS = 600;
    private final boolean smoke;
    private final int color;
    private final int nicotine;
    private net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> snusEffect;
    public SmokableItem(Properties properties,net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect){
        this(properties,false,0,7);snusEffect=effect;
    }

    public SmokableItem(Properties properties, boolean smoke, int color, int nicotine) {
        super(properties.stacksTo(1));
        this.smoke = smoke;
        this.color = color;
        this.nicotine = nicotine;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (smoke && !level.isClientSide()) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.getCount() > 1) {
                ItemStack extras = stack.copy();
                extras.setCount(stack.getCount() - 1);
                stack.setCount(1);
                if (!player.addItem(extras)) player.drop(extras, false, Prediction.SERVER_ONLY);
            }
            CompoundTag data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            if (!data.getBoolean("lit").orElse(false)) {
                data.putBoolean("lit", true);
                data.putInt("burn_ticks", CIGARETTE_BURN_TICKS);
                data.putLong("burn_at", level.getGameTime());
                stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
            }
        }
        player.startUsingItem(hand);
        return InteractionResult.SUCCESS;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) { return USE_TICKS; }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return smoke ? ItemUseAnimation.NONE : ItemUseAnimation.EAT;
    }

    public boolean isSmoke() { return smoke; }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, EquipmentSlot slot) {
        if (smoke) burn(stack, level.getGameTime(), 0, entity);
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remainingUseTicks) {
        if (smoke && level instanceof ServerLevel server){
            burn(stack, server.getGameTime(), 2, user);
            if(USE_TICKS-remainingUseTicks>=80&&user instanceof ServerPlayer player){RespiratoryState.cough(player);player.releaseUsingItem();}
        }
    }

    private static void burn(ItemStack stack, long now, int extra, Entity holder) {
        if (stack.isEmpty()) return;
        CompoundTag data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (!data.getBoolean("lit").orElse(false)) return;
        long last = data.getLong("burn_at").orElse(now);
        int elapsed = (int) Math.clamp(now - last, 0, CIGARETTE_BURN_TICKS);
        int remaining = data.getInt("burn_ticks").orElse(CIGARETTE_BURN_TICKS) - elapsed - extra;
        if (remaining <= 0) {
            stack.shrink(1);
            if (holder instanceof Player player) {
                ItemStack butt = new ItemStack(Vaporworks.CIGARETTE_BUTT);
                if (!player.addItem(butt)) player.drop(butt, false, Prediction.SERVER_ONLY);
            }
        }
        else if (elapsed != 0 || extra != 0) {
            data.putInt("burn_ticks", remaining);
            data.putLong("burn_at", now);
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        }
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity user, int remainingUseTicks) {
        int held = USE_TICKS - remainingUseTicks;
        if (stack.isEmpty() || held < (smoke ? 12 : 25) || !(user instanceof ServerPlayer player)
            || !(level instanceof ServerLevel server)) return false;
        if (smoke) {
            RespiratoryState.puff(player,Math.min(held,120),nicotine,0);
            VaporExhalePayload.send(player, color, .95f, Math.clamp(held / 6, 3, 12), Math.min(held, 100));
            server.playSound(null, player.getX(), player.getY(), player.getZ(), VaporSounds.EXHALE,
                SoundSource.PLAYERS, .35f, .72f);
        }
        NicotineState.consume(player, nicotine);
        player.getCooldowns().addCooldown(stack, smoke ? 24 : 40);
        if (!smoke) {
            if(snusEffect!=null)player.addEffect(new net.minecraft.world.effect.MobEffectInstance(snusEffect,600,0,false,false,true));
            CompoundTag data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            int portions = Math.clamp(data.getInt("portions").orElse(20) - 1, 0, 20);
            if (portions == 0) stack.shrink(1);
            else {
                data.putInt("portions", portions);
                stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
            }
        }
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        if (smoke) {
            CompoundTag data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            int remaining = data.getInt("burn_ticks").orElse(CIGARETTE_BURN_TICKS);
            tooltip.accept(Component.literal(data.getBoolean("lit").orElse(false)
                ? "Тлеет: около " + Math.max(1, remaining / 20) + " с"
                : "Не зажжена"));
        } else {
            CompoundTag data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            if(snusEffect!=null)tooltip.accept(Component.translatable(snusEffect.value().getDescriptionId()).append(" I · 30 с"));
            tooltip.accept(Component.literal("Порций: " + data.getInt("portions").orElse(20) + "/20"));
        }
    }
}
