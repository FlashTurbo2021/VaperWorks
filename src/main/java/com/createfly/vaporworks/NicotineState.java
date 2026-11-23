package com.createfly.vaporworks;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;

/** A small, persistent gameplay meter shared by vapor, tobacco and snus. */
public final class NicotineState {
    private static Holder<MobEffect> withdrawal;
    private static final AttachmentType<Integer> DEPENDENCE = AttachmentRegistry.<Integer>builder()
        .persistent(Codec.INT).copyOnDeath()
        .buildAndRegister(Identifier.fromNamespaceAndPath(Vaporworks.ID, "nicotine_dependence"));
    private static final AttachmentType<Long> LAST_USE = AttachmentRegistry.<Long>builder()
        .persistent(Codec.LONG).copyOnDeath()
        .buildAndRegister(Identifier.fromNamespaceAndPath(Vaporworks.ID, "last_nicotine_use"));

    private NicotineState() {}

    public static void consume(ServerPlayer player, int strength) {
        int current = player.getAttachedOrElse(DEPENDENCE, 0);
        player.setAttached(DEPENDENCE, Math.min(100, current + strength));
        player.setAttached(LAST_USE, player.level().getGameTime());
        player.removeEffect(withdrawal);
    }

    public static void init() {
        withdrawal = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,
            Identifier.fromNamespaceAndPath(Vaporworks.ID, "nicotine_withdrawal"), new WithdrawalEffect());
        ServerLifecycleEvents.SERVER_STARTING.register(server -> VaporConfig.load());
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> updateWithdrawal(newPlayer, false));
        ServerPlayerEvents.JOIN.register(player -> updateWithdrawal(player, false));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                long now = player.level().getGameTime();
                if (now % 200 != 0) continue;
                updateWithdrawal(player, true);
            }
        });
    }

    private static void updateWithdrawal(ServerPlayer player, boolean decay) {
        long now = player.level().getGameTime();
        int dependence = player.getAttachedOrElse(DEPENDENCE, 0);
        long last = player.getAttachedOrElse(LAST_USE, now);
        if (WithdrawalTiming.isActive(dependence, now, last, VaporConfig.withdrawalDelayTicks)) {
            player.addEffect(new MobEffectInstance(withdrawal, 240, 0, false, false, true));
        } else {
            player.removeEffect(withdrawal);
        }
        if (decay && dependence > 0 && WithdrawalTiming.isDue(now, last, VaporConfig.withdrawalDelayTicks)) {
            player.setAttached(DEPENDENCE, dependence - 1);
        }
    }
}
