package com.createfly.vaporworks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

import java.util.UUID;

public final class HookahBlockEntity extends BlockEntity {
    private final HookahSession session = new HookahSession();
    private String connectionId = UUID.randomUUID().toString();

    public HookahBlockEntity(BlockPos pos, BlockState state) { super(HookahContent.BLOCK_ENTITY, pos, state); }
    public HookahSession session() { return session; }
    public String connectionId() { return connectionId; }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveCustomOnly(registries); }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("session", CompoundTag.CODEC, sessionTag());
        output.putString("hookah_id", connectionId);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        connectionId = input.getStringOr("hookah_id", connectionId);
        input.read("session", CompoundTag.CODEC).ifPresent(this::restoreSession);
    }

    public CompoundTag sessionTag() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("water", session.water());
        tag.putInt("tobacco", session.tobacco());
        tag.putInt("heat", session.heat());
        tag.putString("flavor", session.flavor());
        tag.putBoolean("burning", session.burning());
        for (int i = 0; i < 3; i++) tag.putInt("coal_" + i, session.coal(i));
        return tag;
    }

    public void restoreSession(CompoundTag tag) {
        String flavor = tag.getString("flavor").orElse("none");
        if (!HookahContent.TOBACCO.containsKey(flavor)) flavor = "none";
        session.restore(tag.getInt("water").orElse(0), flavor.equals("none") ? 0 : tag.getInt("tobacco").orElse(0),
            tag.getInt("heat").orElse(0), flavor, tag.getBoolean("burning").orElse(false),
            new int[]{tag.getInt("coal_0").orElse(0), tag.getInt("coal_1").orElse(0), tag.getInt("coal_2").orElse(0)});
    }

    public void changed() {
        setChanged();
        if (level == null || level.isClientSide()) return;
        BlockState state = getBlockState();
        BlockState updated = state.setValue(HookahBlock.LIT, session.burning())
            .setValue(HookahBlock.FILLED, session.water() > 0);
        if (state != updated) level.setBlock(worldPosition, updated, 3);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, HookahBlockEntity hookah) {
        if (!(level instanceof ServerLevel server) || level.getGameTime() % 20 != 0) return;
        hookah.session.tickSecond();
        hookah.changed();
        if (hookah.session.burning()) {
            server.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE,
                pos.getX() + .5, pos.getY() + .96, pos.getZ() + .5, 1, .08, .04, .08, .005);
            if (level.getGameTime() % 100 == 0) server.playSound(null, pos,
                SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, .12f, 1.1f);
        }
    }

    public void status(ServerPlayer player) {
        Component flavor = session.tobacco() > 0
            ? Component.translatable("item.vaporworks.hookah_tobacco_" + session.flavor())
            : Component.translatable("hookah.vaporworks.empty");
        player.sendOverlayMessage(Component.translatable("hookah.vaporworks.status", session.water(),
            session.tobacco(), session.heat(), session.coalCount(), flavor));
    }

    public boolean puff(ServerPlayer player, int heldTicks) {
        boolean burnt = session.heat() > 85;
        int consumed = session.puff(heldTicks);
        if (consumed == 0 || !(level instanceof ServerLevel server)) return false;
        changed();
        NicotineState.consume(player, 2);
        RespiratoryState.puff(player,Math.min(heldTicks,120),4,0);
        if (burnt) {
            player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 80, 0));
            player.sendOverlayMessage(Component.translatable("hookah.vaporworks.overheated"));
        }
        int tint = HookahContent.TOBACCO.containsKey(session.flavor())
            ? HookahContent.TOBACCO.get(session.flavor()).color() : 0xE5E3E0;
        VaporExhalePayload.send(player, burnt ? 0xA49C93 : tint, burnt ? 1.1f : 2.2f,
            Math.clamp(consumed * 4, 4, 20), heldTicks);
        server.playSound(null, player.blockPosition(), VaporSounds.EXHALE, SoundSource.PLAYERS, .6f, .7f);
        server.playSound(null, worldPosition, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT,
            SoundSource.BLOCKS, .45f, .65f);
        return true;
    }

    public boolean purge(ServerPlayer player) {
        if (!session.purge() || !(level instanceof ServerLevel server)) return false;
        changed();
        server.sendParticles(new VaporCloudOptions(0xE5E3E0, 1.2f), worldPosition.getX() + .7,
            worldPosition.getY() + .55, worldPosition.getZ() + .5, 8, .12, .1, .12, .025);
        server.playSound(null, worldPosition, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT,
            SoundSource.BLOCKS, .5f, 1.1f);
        player.sendOverlayMessage(Component.translatable("hookah.vaporworks.purged"));
        return true;
    }
}
