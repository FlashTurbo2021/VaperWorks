package com.createfly.vaporworks;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.InteractionHand;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.Level;
import team.reborn.energy.api.base.SimpleEnergyItem;

import java.util.function.Consumer;
import java.util.Locale;

public final class VaporDeviceItem extends Item implements SimpleEnergyItem {
    public enum Kind { DISPOSABLE, POD, BOX }

    private static final int MAX_USE_TICKS = 72000;
    private static final int MAX_DRAW_TICKS = 120;
    private static final int MIN_DRAW_TICKS = 6;

    private final Kind kind;
    private final int tankCapacity;
    private final int legacyTankCapacity;
    private final long batteryCapacity;
    private final int maxWatts;
    private final int popOdds;
    private final String initialFlavor;
    private final boolean rechargeable;
    private final int minimumWatts;

    public VaporDeviceItem(Properties properties, Kind kind, int initialLiquid, long batteryCapacity, int maxWatts) {
        this(properties, kind, initialLiquid, batteryCapacity, maxWatts, 0);
    }

    public VaporDeviceItem(Properties properties, Kind kind, int initialLiquid, long batteryCapacity, int maxWatts, int popOdds) {
        this(properties, kind, initialLiquid, batteryCapacity, maxWatts, popOdds, "berry", false);
    }

    public VaporDeviceItem(Properties properties, Kind kind, int initialLiquid, long batteryCapacity, int maxWatts,
                           int popOdds, String initialFlavor, boolean rechargeable) {
        this(properties, kind, initialLiquid, batteryCapacity, maxWatts, popOdds, initialFlavor, rechargeable,
            kind == Kind.BOX ? 10 : 6);
    }

    public VaporDeviceItem(Properties properties, Kind kind, int initialLiquid, long batteryCapacity, int maxWatts,
                           int popOdds, String initialFlavor, boolean rechargeable, int minimumWatts) {
        super(properties.stacksTo(1));
        this.kind = kind;
        this.legacyTankCapacity=initialLiquid;
        this.tankCapacity = kind == Kind.DISPOSABLE ? Math.max(2,Math.round(initialLiquid*.25f))
            : initialLiquid > 0 ? initialLiquid : kind == Kind.BOX ? 6 : 2;
        this.batteryCapacity = batteryCapacity;
        this.maxWatts = maxWatts;
        this.popOdds = kind == Kind.DISPOSABLE ? Math.max(0, popOdds) : 0;
        this.initialFlavor = initialFlavor;
        this.rechargeable = rechargeable;
        this.minimumWatts = minimumWatts;
    }

    @Override public long getEnergyCapacity(ItemStack stack) { return batteryCapacity; }
    @Override public long getEnergyMaxInput(ItemStack stack) { return kind == Kind.DISPOSABLE && !rechargeable ? 0 : 300; }
    @Override public long getEnergyMaxOutput(ItemStack stack) { return 0; }

    private CompoundTag state(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    private void save(ItemStack stack, CompoundTag data) {
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
    }

    private int integer(CompoundTag tag, String key, int fallback) {
        return tag.getInt(key).orElse(fallback);
    }

    private String string(CompoundTag tag, String key, String fallback) {
        return tag.getString(key).orElse(fallback);
    }

    private int defaultWatts() { return kind == Kind.BOX ? 25 : kind == Kind.POD ? 10 : maxWatts; }

    private int liquidUnits(CompoundTag tag) {
        if (tag.contains("liquid_u")) return integer(tag, "liquid_u", 0);
        return (int)Math.clamp((long)integer(tag, "liquid", 0) * 1000, 0, Integer.MAX_VALUE);
    }

    private void migrateLiquid(CompoundTag tag) {
        int units=liquidUnits(tag);
        // Keep deliberate NBT overfills; migrate only ordinary old disposable tanks.
        if(kind==Kind.DISPOSABLE&&!tag.contains("tank_capacity_u")&&units<=legacyTankCapacity*1000)units=SmokeHealth.migrateTank(units,legacyTankCapacity*1000,tankCapacity*1000);
        tag.putInt("liquid_u",Math.max(0,units));
        tag.putInt("tank_capacity_u",tankCapacity*1000);
        tag.remove("liquid");
        if(!tag.contains("nicotine"))tag.putInt("nicotine",kind==Kind.DISPOSABLE?20:6);
    }

    public int capacityMl(){return tankCapacity;}
    public int maximumWatts(){return maxWatts;}
    public boolean rechargeable(){return kind!=Kind.DISPOSABLE||rechargeable;}
    public void initialize(ItemStack stack){
        CompoundTag tag=state(stack);
        if(!tag.getBoolean("initialized").orElse(false)){
            tag.putBoolean("initialized",true);
            if(!tag.contains("liquid")&&!tag.contains("liquid_u")){
                tag.putInt("liquid_u",kind==Kind.DISPOSABLE?tankCapacity*1000:0);
                tag.putInt("tank_capacity_u",tankCapacity*1000);
            }
            tag.putInt("watts",defaultWatts());tag.putInt("coil",100);
            tag.putString("flavor",kind==Kind.DISPOSABLE?initialFlavor:"none");
            if(kind==Kind.DISPOSABLE&&getStoredEnergy(stack)==0)setStoredEnergy(stack,batteryCapacity);
        }
        migrateLiquid(tag);save(stack,tag);
    }

    public static String formatLiquid(int units) {
        return String.format(Locale.ROOT, "%.2f", units / 1000.0);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            if (!player.isShiftKeyDown() && !hasServiceItem(player, hand)) player.startUsingItem(hand);
            return InteractionResult.SUCCESS;
        }
        initialize(stack);
        CompoundTag tag=state(stack);

        if (player.isShiftKeyDown()) {
            if (kind != Kind.DISPOSABLE) {
                int step = kind == Kind.BOX ? 5 : 2;
                int next = integer(tag, "watts", defaultWatts()) + step;
                tag.putInt("watts", next > maxWatts ? minimumWatts : next);
                player.sendSystemMessage(Component.literal("Мощность: " + integer(tag, "watts", 0) + " Вт"));
            }
            save(stack, tag);
            return InteractionResult.SUCCESS;
        }

        if (tryService(player, hand, tag)) {
            save(stack, tag);
            return InteractionResult.SUCCESS;
        }

        int liquid = liquidUnits(tag);
        long last = tag.getLong("last_puff").orElse(0L);
        int watts = integer(tag, "watts", defaultWatts());
        if (level.getGameTime() >= last && level.getGameTime() - last < 8 && last != 0) return InteractionResult.FAIL;
        if (liquid < liquidCost(watts, MIN_DRAW_TICKS)) return message(player, "Жидкость закончилась");
        if (getStoredEnergy(stack) < energyCost(watts, MIN_DRAW_TICKS)) return message(player, "Аккумулятор разряжен");
        save(stack, tag);
        player.startUsingItem(hand);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), VaporSounds.INHALE, SoundSource.PLAYERS, 0.45f, 1f);
        return InteractionResult.SUCCESS;
    }

    public void removeCoil(Player player, ItemStack stack) {
        if (!player.isShiftKeyDown() || !player.getOffhandItem().isEmpty()) return;
        CompoundTag tag = state(stack);
        if (!tag.getBoolean("infinite_coil").orElse(false)) return;
        ItemStack removed = new ItemStack(Vaporworks.INFINITE_COIL);
        CompoundTag coilData = new CompoundTag();
        coilData.putInt("coil", integer(tag, "coil", 100));
        removed.set(DataComponents.CUSTOM_DATA, CustomData.of(coilData));
        tag.putBoolean("infinite_coil", false);
        tag.putInt("coil", 0);
        save(stack, tag);
        if (!player.addItem(removed)) player.drop(removed, false, Prediction.SERVER_ONLY);
        player.sendSystemMessage(Component.literal("Испаритель снят"));
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) { return MAX_USE_TICKS; }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) { return ItemUseAnimation.NONE; }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remainingUseTicks) {
        int held = MAX_USE_TICKS - remainingUseTicks;
        if (held >= MAX_DRAW_TICKS) {
            user.releaseUsingItem();
            return;
        }
        if (level.isClientSide() || !(user instanceof Player player)) return;
        if(held>=80&&player instanceof ServerPlayer serverPlayer){RespiratoryState.cough(serverPlayer);player.releaseUsingItem();return;}
        CompoundTag tag = state(stack);
        int watts = integer(tag, "watts", defaultWatts());
        if (energyCost(watts, held) > getStoredEnergy(stack) || liquidCost(watts, held) > liquidUnits(tag)) {
            player.releaseUsingItem();
            return;
        }
        if (held % 4 == 0)
            player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 8, 0, false, false, false));
        if (held > 0 && held < MAX_DRAW_TICKS && held % 20 == 0)
            level.playSound(null, player.getX(), player.getY(), player.getZ(), VaporSounds.INHALE, SoundSource.PLAYERS, 0.35f, 0.9f);
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity user, int remainingUseTicks) {
        if (!level.isClientSide() && user instanceof Player player) {
            int held = Math.clamp(MAX_USE_TICKS - remainingUseTicks, 0, MAX_DRAW_TICKS);
            CompoundTag tag = state(stack);
            int watts = integer(tag, "watts", defaultWatts());
            while (held >= MIN_DRAW_TICKS &&
                   (liquidCost(watts, held) > liquidUnits(tag) || energyCost(watts, held) > getStoredEnergy(stack)))
                held--;
            if (held >= MIN_DRAW_TICKS) completePuff(level, player, stack, held);
        }
        return false;
    }

    private long energyCost(int watts, int heldTicks) {
        return Math.max(30L, (long) watts * heldTicks / 2);
    }

    private int liquidCost(int watts, int heldTicks) {
        return Math.max(12, heldTicks * (2 + watts / 40));
    }

    private void completePuff(Level level, Player player, ItemStack stack, int heldTicks) {
        CompoundTag tag = state(stack);
        migrateLiquid(tag);
        int liquid = liquidUnits(tag);
        int coil = integer(tag, "coil", 100);
        int heat = integer(tag, "heat", 0);
        int watts = integer(tag, "watts", defaultWatts());
        long energy = energyCost(watts, heldTicks);
        if (liquid < liquidCost(watts, heldTicks) || getStoredEnergy(stack) < energy) {
            message(player, liquid < liquidCost(watts, heldTicks) ? "Жидкость закончилась" : "Аккумулятор разряжен");
            return;
        }

        // Cooling depends on elapsed ticks, while the coil loses durability with use.
        long last = tag.getLong("last_puff").orElse(0L);
        heat = Math.max(0, heat - (int) Math.min(100, Math.max(0L, level.getGameTime() - last) / 10));
        boolean burnt = !tag.getBoolean("infinite_coil").orElse(false) && (coil <= 0 || heat >= 90);
        int draw = liquidCost(watts, heldTicks);
        tag.putInt("liquid_u", liquid - draw);
        tag.putInt("coil", Math.max(0, coil - Math.max(1, heldTicks / 25)));
        tag.putInt("heat", Math.min(100, heat + Math.max(5, watts * heldTicks / 40)));
        tag.putLong("last_puff", level.getGameTime());
        tag.putInt("puffs", integer(tag, "puffs", 0) + 1);
        tryUseEnergy(stack, energy);
        save(stack, tag);
        if (player instanceof ServerPlayer serverPlayer){
            int nicotine=Math.clamp(integer(tag,"nicotine",6),0,50);
            if(nicotine>0)NicotineState.consume(serverPlayer,Math.max(1,(nicotine*draw+2999)/3000));
            RespiratoryState.puff(serverPlayer,heldTicks,nicotine,watts);
        }
        player.getCooldowns().addCooldown(stack, 8);
        if (burnt) {
            player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 80, 0));
            if (player instanceof ServerPlayer serverPlayer) serverPlayer.sendOverlayMessage(Component.literal("Гарь: замените испаритель и дайте устройству остыть"));
        } else if (string(tag, "flavor", "none").equals("bad_mix")) {
            player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 100, 0));
            if (player instanceof ServerPlayer serverPlayer) serverPlayer.sendOverlayMessage(Component.literal("Жидкости смешались: испорченный вкус вызывает тошноту"));
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), VaporSounds.EXHALE, SoundSource.PLAYERS, 0.65f, 1f);
        if (level instanceof ServerLevel server) {
            emitVapor(player, string(tag, "flavor", "berry"), watts, heldTicks, burnt);
            if (popOdds > 0 && player.getRandom().nextInt(popOdds) == 0) {
                server.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(),
                    SoundSource.PLAYERS, 0.75f, 1.4f);
                server.sendParticles(ParticleTypes.FLAME, player.getX(), player.getEyeY() - 0.25, player.getZ(),
                    14, 0.2, 0.2, 0.2, 0.04);
                server.sendParticles(new VaporCloudOptions(0x555555, 1.6f),
                    player.getX(), player.getEyeY() - 0.25, player.getZ(), 12, 0.2, 0.2, 0.2, 0.04);
                player.igniteForSeconds(3);
                player.hurtServer(server, player.damageSources().onFire(), 2.0f);
                player.sendSystemMessage(Component.literal("Одноразка хлопнула и обожгла руку!"));
                stack.shrink(1);
            }
        }
    }

    private void emitVapor(Player player, String flavor, int watts, int heldTicks,
                           boolean burnt) {
        float density = flavorVapor(flavor);
        int amount = Math.clamp(Math.round((2f + watts / 18f) * density * heldTicks / 20f), 2, 24);
        if (burnt) amount = Math.max(1, amount / 3);
        int color = burnt ? 0x888888 : flavorColor(flavor);
        float size = 1.2f + watts / 70f + heldTicks / 100f;
        if (flavor.equals("fog")) size *= 1.12f;
        if (player instanceof ServerPlayer serverPlayer)
            VaporExhalePayload.send(serverPlayer, color, Math.clamp(size, .5f, 2.6f), amount, heldTicks);
    }

    private float flavorVapor(String flavor) {
        return switch (flavor) {
            case "fog" -> 2.8f;
            case "cloud" -> 1.8f;
            case "mint" -> .6f;
            case "citrus" -> 1.25f;
            case "grape" -> 1.5f;
            case "watermelon" -> 1.2f;
            case "cola" -> 1.1f;
            case "vanilla" -> 1.7f;
            case "coffee" -> .9f;
            case "tropical" -> 1.4f;
            case "tobacco" -> .8f;
            case "apple" -> 1.0f;
            case "ice" -> 1.3f;
            case "coconut_ice_cream" -> 1.7f;
            case "sweet_mint" -> .65f;
            case "lemon_cactus", "limoncello", "grapefruit" -> 1.15f;
            case "bilberry_buckthorn_cranberry", "blueberry_buckthorn_cranberry",
                 "blackberry_raspberry_lemon", "blackberry_soda", "wild_berries" -> 1.4f;
            case "ice_baby", "mint_menthol_eucalyptus" -> .7f;
            case "berry_yogurt", "gummy_bears" -> 1.6f;
            case "bad_mix" -> .8f;
            default -> 1f;
        };
    }

    private int flavorColor(String flavor) {
        return switch (flavor) {
            case "fog" -> 0xE6E9F2;
            case "cloud" -> 0xC2DCF2;
            case "mint" -> 0xA2E8D8;
            case "citrus" -> 0xFFE0A0;
            case "grape" -> 0xB694D8;
            case "watermelon" -> 0xF5A8B0;
            case "cola" -> 0xB9A085;
            case "vanilla" -> 0xF1E5C5;
            case "coffee" -> 0xB8A08D;
            case "tropical" -> 0xFFD4A0;
            case "tobacco" -> 0xB5A899;
            case "apple" -> 0xBAE0B3;
            case "ice" -> 0xC5EDF5;
            case "pineapple_lemon" -> 0xFFE288;
            case "watermelon_cherry" -> 0xF7A0B5;
            case "bilberry_buckthorn_cranberry" -> 0xBD99D7;
            case "grapefruit" -> 0xFFC5A7;
            case "blackberry_raspberry_lemon" -> 0xC99ACB;
            case "kiwi_strawberry_lemon" -> 0xCAE69F;
            case "coconut_ice_cream" -> 0xF3F1E7;
            case "lemon_cactus" -> 0xD9F49C;
            case "limoncello" -> 0xF7EDA5;
            case "sweet_mint" -> 0xB4EFE0;
            case "blackberry_soda" -> 0xB98DD2;
            case "blackcurrant_soda" -> 0xA47EC9;
            case "blueberry_buckthorn_cranberry" -> 0xA7BBE5;
            case "blueberry_soda" -> 0xBDD6F4;
            case "starfruit" -> 0xF4E3A2;
            case "gabba_kiwi_aloe" -> 0xBCE9AC;
            case "ice_baby" -> 0xDCEFF5;
            case "pineapple_lychee" -> 0xF4D7B7;
            case "pomegranate_lime_soda" -> 0xE9A9B9;
            case "sicilian_orange_strawberry" -> 0xF8CAA6;
            case "berry_skittles" -> 0xEBAED5;
            case "strawberry_kiwi_lemon" -> 0xF2B1BB;
            case "cactus_lemon" -> 0xD6ECA5;
            case "cranberry_grape" -> 0xC79DBF;
            case "gummy_bears" -> 0xF6D2A6;
            case "strawberry_watermelon" -> 0xF6B5BE;
            case "bilberry_raspberry_lemon" -> 0xBDA7D8;
            case "cherry_lemon" -> 0xEBA6AA;
            case "cranberry_soda" -> 0xEFB6C5;
            case "candy_apple" -> 0xCEE8AF;
            case "exotic" -> 0xEAC2B1;
            case "caffeine" -> 0xC8B4A2;
            case "double_apple" -> 0xC5E3B5;
            case "wild_berries" -> 0xCDA4C8;
            case "berry_yogurt" -> 0xF1D8E5;
            case "mint_menthol_eucalyptus" -> 0xBCEFE4;
            case "kiwi_lemon" -> 0xDBEEB0;
            case "multifruit" -> 0xF4D1B5;
            case "cherry_cola_mint_tea" -> 0xC9ADB0;
            case "bad_mix" -> 0x8D8978;
            default -> 0xEAA8CA;
        };
    }

    private InteractionResult message(Player player, String text) {
        player.sendSystemMessage(Component.literal(text));
        return InteractionResult.FAIL;
    }

    private boolean tryService(Player player, InteractionHand deviceHand, CompoundTag tag) {
        InteractionHand other = deviceHand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ItemStack supply = player.getItemInHand(other);
        if (kind != Kind.DISPOSABLE && supply.getItem() instanceof JuiceItem juice) {
            int amount = liquidUnits(tag);
            String oldFlavor = string(tag, "flavor", "none");
            String newFlavor = juice.flavor(supply);
            boolean infinite = juice instanceof InfiniteJuiceItem;
            if (amount >= tankCapacity * 1000 && (!infinite || oldFlavor.equals(newFlavor))) return false;
            int free=Math.max(0,tankCapacity*1000-amount);
            int added=infinite?free:Math.min(free,juice.remaining(supply));
            if(added<=0&&!infinite)return false;
            int strength=infinite?juice.strength(supply):SmokeHealth.mix(amount,integer(tag,"nicotine",6),added,juice.strength(supply));
            tag.putInt("liquid_u",amount+added);
            tag.putInt("nicotine",strength);
            boolean mixed = !infinite && amount > 0 && !oldFlavor.equals("none") && !oldFlavor.equals(newFlavor);
            tag.putString("flavor", mixed ? "bad_mix" : newFlavor);
            if (!infinite) juice.drain(player,supply,added);
            player.sendSystemMessage(Component.literal(mixed
                ? "Жидкости смешались: получилась испорченная смесь"
                : "Заправлено: " + newFlavor));
            return true;
        }
        if (!tag.getBoolean("infinite_coil").orElse(false)
            && ((kind != Kind.DISPOSABLE && supply.is(Vaporworks.COIL)) || supply.is(Vaporworks.INFINITE_COIL))
            && (integer(tag, "coil", 100) < 100
                || supply.is(Vaporworks.INFINITE_COIL) != tag.getBoolean("infinite_coil").orElse(false))) {
            int coilHealth = supply.is(Vaporworks.INFINITE_COIL)
                ? supply.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt("coil").orElse(100)
                : 100;
            tag.putInt("coil", coilHealth);
            tag.putInt("heat", 0);
            tag.putBoolean("infinite_coil", supply.is(Vaporworks.INFINITE_COIL));
            supply.shrink(1);
            player.sendSystemMessage(Component.literal(tag.getBoolean("infinite_coil").orElse(false)
                ? "Установлен испаритель без гарика (остаток " + coilHealth + "%)" : "Испаритель заменён"));
            return true;
        }
        if (supply.is(Vaporworks.EMPTY_POD) && kind == Kind.POD && liquidUnits(tag) == 0) {
            tag.putInt("coil", 100);
            tag.putInt("heat", 0);
            supply.shrink(1);
            player.sendSystemMessage(Component.literal("Картридж заменён"));
            return true;
        }
        return false;
    }

    private boolean hasServiceItem(Player player, InteractionHand deviceHand) {
        InteractionHand other = deviceHand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ItemStack supply = player.getItemInHand(other);
        CompoundTag tag = state(player.getItemInHand(deviceHand));
        return (kind != Kind.DISPOSABLE && supply.getItem() instanceof JuiceItem juice
                && (liquidUnits(tag) < tankCapacity * 1000
                    || (juice instanceof InfiniteJuiceItem
                        && !juice.flavor(supply).equals(string(tag, "flavor", "none")))))
            || (!tag.getBoolean("infinite_coil").orElse(false)
                && ((kind != Kind.DISPOSABLE && supply.is(Vaporworks.COIL)) || supply.is(Vaporworks.INFINITE_COIL))
                && (integer(tag, "coil", 100) < 100
                    || supply.is(Vaporworks.INFINITE_COIL) != tag.getBoolean("infinite_coil").orElse(false)))
            || (supply.is(Vaporworks.EMPTY_POD) && kind == Kind.POD && liquidUnits(tag) == 0);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        CompoundTag data = state(stack);
        boolean initialized = data.getBoolean("initialized").orElse(false);
        if(initialized)migrateLiquid(data);
        long shownCharge = !initialized && kind == Kind.DISPOSABLE ? batteryCapacity : getStoredEnergy(stack);
        tooltip.accept(Component.literal("Заряд: " + Math.round(100.0 * shownCharge / batteryCapacity) + "% · испаритель: "
            + integer(data, "coil", 100) + "%"));
        tooltip.accept(Component.literal(formatLiquid(initialized ? liquidUnits(data) : kind == Kind.DISPOSABLE ? tankCapacity * 1000 : 0)
            + "/" + tankCapacity + " мл · " + integer(data,"nicotine",kind==Kind.DISPOSABLE?20:6) + " мг/мл"));
        tooltip.accept(Component.literal(integer(data, "watts", defaultWatts()) + " Вт · макс. " + maxWatts + " Вт"
            + (rechargeable() ? "" : " · без зарядки")));
        String flavor = string(data, "flavor", kind == Kind.DISPOSABLE ? initialFlavor : "none");
        if (!flavor.equals("none") && !(kind == Kind.DISPOSABLE && flavor.equals(initialFlavor)))
            tooltip.accept(Component.translatable("flavor.vaporworks." + flavor));
    }

    @Override public boolean isBarVisible(ItemStack stack) { return displayedCharge(stack) > 0; }
    @Override public int getBarWidth(ItemStack stack) { return Math.round(13f * displayedCharge(stack) / batteryCapacity); }
    @Override public int getBarColor(ItemStack stack) { return 0x44DDFF; }

    private long displayedCharge(ItemStack stack) {
        return kind == Kind.DISPOSABLE && !state(stack).getBoolean("initialized").orElse(false)
            ? batteryCapacity : getStoredEnergy(stack);
    }
}
