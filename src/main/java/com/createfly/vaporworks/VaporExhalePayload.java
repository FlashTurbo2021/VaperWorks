package com.createfly.vaporworks;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/** One notification starts a whole animated exhale; individual particles are never networked. */
public record VaporExhalePayload(int entityId, int color, float size, int amount, int duration) implements CustomPacketPayload {
    public static final Type<VaporExhalePayload> TYPE =
        new Type<>(Identifier.fromNamespaceAndPath(Vaporworks.ID, "exhale"));
    public static final StreamCodec<RegistryFriendlyByteBuf, VaporExhalePayload> CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, VaporExhalePayload::entityId,
        ByteBufCodecs.INT, VaporExhalePayload::color,
        ByteBufCodecs.FLOAT, VaporExhalePayload::size,
        ByteBufCodecs.VAR_INT, VaporExhalePayload::amount,
        ByteBufCodecs.VAR_INT, VaporExhalePayload::duration,
        VaporExhalePayload::new);

    public VaporExhalePayload {
        size = Float.isFinite(size) ? Math.clamp(size, .4f, 2.6f) : 1;
        amount = Math.clamp(amount, 1, SmokeDynamics.MAX_PARTICLES_PER_BREATH);
        duration = Math.clamp(duration, 8, 60);
    }

    @Override public Type<VaporExhalePayload> type() { return TYPE; }

    public static void init() { PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC); }

    public static void send(ServerPlayer player, int color, float size, int oldAmount, int drawTicks) {
        RespiratoryState.exhale(player);
        VaporExhalePayload payload = new VaporExhalePayload(player.getId(), color, size,
            SmokeDynamics.budgetForPuff(oldAmount), SmokeDynamics.durationForDraw(drawTicks));
        if (ServerPlayNetworking.canSend(player, TYPE)) ServerPlayNetworking.send(player, payload);
        for (ServerPlayer observer : PlayerLookup.tracking(player)) {
            if (observer != player && ServerPlayNetworking.canSend(observer, TYPE))
                ServerPlayNetworking.send(observer, payload);
        }
    }
}
