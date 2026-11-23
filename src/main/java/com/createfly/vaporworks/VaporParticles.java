package com.createfly.vaporworks;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

public final class VaporParticles {
    public static final ParticleType<VaporCloudOptions> CLOUD = Registry.register(
        BuiltInRegistries.PARTICLE_TYPE,
        Identifier.fromNamespaceAndPath(Vaporworks.ID, "vapor_cloud"),
        new ParticleType<VaporCloudOptions>(false) {
            @Override public MapCodec<VaporCloudOptions> codec() { return VaporCloudOptions.CODEC; }
            @Override public StreamCodec<? super RegistryFriendlyByteBuf, VaporCloudOptions> streamCodec() {
                return VaporCloudOptions.STREAM_CODEC;
            }
        });

    private VaporParticles() {}
    public static void init() {}
}
