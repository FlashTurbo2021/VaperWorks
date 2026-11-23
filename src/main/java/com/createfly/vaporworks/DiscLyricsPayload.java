package com.createfly.vaporworks;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
public record DiscLyricsPayload(String json) implements CustomPacketPayload {
 public static final Type<DiscLyricsPayload> TYPE=new Type<>(Identifier.fromNamespaceAndPath(Vaporworks.ID,"disc_lyrics"));
 public static final StreamCodec<RegistryFriendlyByteBuf,DiscLyricsPayload> CODEC=StreamCodec.composite(ByteBufCodecs.STRING_UTF8,DiscLyricsPayload::json,DiscLyricsPayload::new);
 public Type<DiscLyricsPayload> type(){return TYPE;}
}
