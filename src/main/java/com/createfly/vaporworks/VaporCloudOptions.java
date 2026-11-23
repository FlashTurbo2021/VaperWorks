package com.createfly.vaporworks;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record VaporCloudOptions(int color, float size) implements ParticleOptions {
    public static final MapCodec<VaporCloudOptions> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        Codec.INT.fieldOf("color").forGetter(VaporCloudOptions::color),
        Codec.FLOAT.fieldOf("size").forGetter(VaporCloudOptions::size)
    ).apply(i, VaporCloudOptions::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, VaporCloudOptions> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.INT, VaporCloudOptions::color,
        ByteBufCodecs.FLOAT, VaporCloudOptions::size,
        VaporCloudOptions::new
    );

    @Override public ParticleType<VaporCloudOptions> getType() { return VaporParticles.CLOUD; }
}
