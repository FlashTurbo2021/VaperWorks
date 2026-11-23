package com.createfly.vaporworks;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

public record RemoveCoilPayload() implements CustomPacketPayload {
    public static final RemoveCoilPayload INSTANCE = new RemoveCoilPayload();
    public static final Type<RemoveCoilPayload> TYPE =
        new Type<>(Identifier.fromNamespaceAndPath(Vaporworks.ID, "remove_coil"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RemoveCoilPayload> CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<RemoveCoilPayload> type() { return TYPE; }

    public static void init() {
        PayloadTypeRegistry.serverboundPlay().register(TYPE, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(TYPE, (payload, context) ->
            context.server().execute(() -> {
                var player = context.player();
                ItemStack stack = player.getMainHandItem();
                if (stack.getItem() instanceof VaporDeviceItem device)
                    device.removeCoil(player, stack);
            }));
    }
}
