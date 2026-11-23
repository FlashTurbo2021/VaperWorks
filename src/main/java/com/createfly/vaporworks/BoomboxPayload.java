package com.createfly.vaporworks;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
public record BoomboxPayload(String json) implements CustomPacketPayload {
 public static final Type<BoomboxPayload> TYPE=new Type<>(Identifier.fromNamespaceAndPath(Vaporworks.ID,"boombox"));
 public static final StreamCodec<RegistryFriendlyByteBuf,BoomboxPayload> CODEC=StreamCodec.composite(ByteBufCodecs.STRING_UTF8,BoomboxPayload::json,BoomboxPayload::new);
 public Type<BoomboxPayload> type(){return TYPE;}
}
