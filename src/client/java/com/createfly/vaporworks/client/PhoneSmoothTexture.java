package com.createfly.vaporworks.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.renderer.texture.DynamicTexture;

/** Dynamic phone images use the same linear sampling as the bundled UI artwork. */
final class PhoneSmoothTexture extends DynamicTexture {
    PhoneSmoothTexture(String label,NativeImage image){
        super(()->label,image);
        sampler=RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
    }
}
