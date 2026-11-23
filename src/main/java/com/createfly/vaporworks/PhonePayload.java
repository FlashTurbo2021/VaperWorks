package com.createfly.vaporworks;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public final class PhonePayload {
    public record Action(String action, String target, String text, int value) implements CustomPacketPayload {
        public static final Type<Action> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Vaporworks.ID, "phone_action"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Action> CODEC = StreamCodec.of((b,p) -> {
            b.writeUtf(p.action, 16); b.writeUtf(p.target, 8192); b.writeUtf(p.text, 256); b.writeVarInt(p.value);
        }, b -> new Action(b.readUtf(16), b.readUtf(8192), b.readUtf(256), b.readVarInt()));
        public Type<Action> type() { return TYPE; }
    }
    public record State(PhoneData.Snapshot snapshot) implements CustomPacketPayload {
        public static final Type<State> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Vaporworks.ID, "phone_state"));
        public static final StreamCodec<RegistryFriendlyByteBuf, State> CODEC = StreamCodec.of(
            (b,p) -> b.writeUtf(PhoneData.JSON.toJson(p.snapshot), 65536),
            b -> new State(PhoneData.JSON.fromJson(b.readUtf(65536), PhoneData.Snapshot.class)));
        public Type<State> type() { return TYPE; }
    }
    public record Comms(PhoneComms.State state) implements CustomPacketPayload {
        public static final Type<Comms> TYPE=new Type<>(Identifier.fromNamespaceAndPath(Vaporworks.ID,"phone_comms"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Comms> CODEC=StreamCodec.of(
            (b,p)->b.writeUtf(PhoneData.JSON.toJson(p.state),2048),
            b->new Comms(PhoneData.JSON.fromJson(b.readUtf(2048),PhoneComms.State.class)));
        public Type<Comms> type(){return TYPE;}
    }
    public record Alert(int entityId,int sound) implements CustomPacketPayload {
        public static final Type<Alert> TYPE=new Type<>(Identifier.fromNamespaceAndPath(Vaporworks.ID,"phone_alert"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Alert> CODEC=StreamCodec.of(
            (b,p)->{b.writeVarInt(p.entityId);b.writeVarInt(p.sound);},b->new Alert(b.readVarInt(),b.readVarInt()));
        public Type<Alert> type(){return TYPE;}
    }
    public record Spy(PhoneSpy.State state) implements CustomPacketPayload {
        public static final Type<Spy> TYPE=new Type<>(Identifier.fromNamespaceAndPath(Vaporworks.ID,"phone_spy"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Spy> CODEC=StreamCodec.of(
            (b,p)->b.writeUtf(PhoneData.JSON.toJson(p.state),65536),b->new Spy(PhoneData.JSON.fromJson(b.readUtf(65536),PhoneSpy.State.class)));
        public Type<Spy> type(){return TYPE;}
    }
    public record History(String target,java.util.List<PhoneData.Message> messages,boolean more,PhoneData.Group group) implements CustomPacketPayload {
        public static final Type<History> TYPE=new Type<>(Identifier.fromNamespaceAndPath(Vaporworks.ID,"phone_history"));
        public static final StreamCodec<RegistryFriendlyByteBuf,History> CODEC=StreamCodec.of(
            (b,p)->b.writeUtf(PhoneData.JSON.toJson(p),65536),b->PhoneData.JSON.fromJson(b.readUtf(65536),History.class));
        public Type<History> type(){return TYPE;}
    }
    public record DiscStart(java.util.UUID id,int slot,String name,String extension,int size) implements CustomPacketPayload {
        public static final Type<DiscStart> TYPE=new Type<>(Identifier.fromNamespaceAndPath(Vaporworks.ID,"disc_start"));
        public static final StreamCodec<RegistryFriendlyByteBuf,DiscStart> CODEC=StreamCodec.of(
            (b,p)->{b.writeUUID(p.id);b.writeVarInt(p.slot);b.writeUtf(p.name,64);b.writeUtf(p.extension,3);b.writeVarInt(p.size);},
            b->new DiscStart(b.readUUID(),b.readVarInt(),b.readUtf(64),b.readUtf(3),b.readVarInt()));
        public Type<DiscStart> type(){return TYPE;}
    }
    public record DiscChunk(java.util.UUID id,int offset,byte[] bytes) implements CustomPacketPayload {
        public static final Type<DiscChunk> TYPE=new Type<>(Identifier.fromNamespaceAndPath(Vaporworks.ID,"disc_chunk"));
        public static final StreamCodec<RegistryFriendlyByteBuf,DiscChunk> CODEC=StreamCodec.of(
            (b,p)->{b.writeUUID(p.id);b.writeVarInt(p.offset);b.writeByteArray(p.bytes);},
            b->new DiscChunk(b.readUUID(),b.readVarInt(),b.readByteArray(24576)));
        public Type<DiscChunk> type(){return TYPE;}
    }
    public record DiscProgress(java.util.UUID id,int offset,String status,boolean done) implements CustomPacketPayload {
        public static final Type<DiscProgress> TYPE=new Type<>(Identifier.fromNamespaceAndPath(Vaporworks.ID,"disc_progress"));
        public static final StreamCodec<RegistryFriendlyByteBuf,DiscProgress> CODEC=StreamCodec.of(
            (b,p)->{b.writeUUID(p.id);b.writeVarInt(p.offset);b.writeUtf(p.status,256);b.writeBoolean(p.done);},
            b->new DiscProgress(b.readUUID(),b.readVarInt(),b.readUtf(256),b.readBoolean()));
        public Type<DiscProgress> type(){return TYPE;}
    }
    /** Shared chunk envelope. Server validates direction, operation and authorization. */
    public record Round(String operation,java.util.UUID id,String target,int value,byte[] bytes) implements CustomPacketPayload {
        public static final Type<Round> UP=new Type<>(Identifier.fromNamespaceAndPath(Vaporworks.ID,"round_up"));
        public static final Type<Round> DOWN=new Type<>(Identifier.fromNamespaceAndPath(Vaporworks.ID,"round_down"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Round> CODEC=StreamCodec.of(
            (b,p)->{b.writeUtf(p.operation,16);b.writeUUID(p.id);b.writeUtf(p.target,256);b.writeVarInt(p.value);b.writeByteArray(p.bytes);},
            b->new Round(b.readUtf(16),b.readUUID(),b.readUtf(256),b.readVarInt(),b.readByteArray(24576)));
        public Type<Round> type(){return operation.startsWith("s_")?DOWN:UP;}
    }
    public record Navigation(PhoneNavigator.Data data) implements CustomPacketPayload {
        public static final Type<Navigation> TYPE=new Type<>(Identifier.fromNamespaceAndPath(Vaporworks.ID,"phone_navigation"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Navigation> CODEC=StreamCodec.of(
            (b,p)->b.writeUtf(PhoneData.JSON.toJson(p.data),524288),
            b->new Navigation(PhoneData.JSON.fromJson(b.readUtf(524288),PhoneNavigator.Data.class)));
        public Type<Navigation> type(){return TYPE;}
    }
    public record Cards(PhoneDurak.State state) implements CustomPacketPayload {
        public static final Type<Cards> TYPE=new Type<>(Identifier.fromNamespaceAndPath(Vaporworks.ID,"phone_cards"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Cards> CODEC=StreamCodec.of(
            (b,p)->b.writeUtf(PhoneData.JSON.toJson(p.state),65536),
            b->new Cards(PhoneData.JSON.fromJson(b.readUtf(65536),PhoneDurak.State.class)));
        public Type<Cards> type(){return TYPE;}
    }
    private PhonePayload() {}
}
