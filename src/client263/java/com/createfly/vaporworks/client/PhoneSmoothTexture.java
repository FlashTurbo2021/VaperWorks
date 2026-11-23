package com.createfly.vaporworks.client;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.DynamicTexture;
final class PhoneSmoothTexture extends DynamicTexture {PhoneSmoothTexture(String label,NativeImage image){super(()->label,image);sampler=com.mojang.blaze3d.systems.RenderSystem.getSamplerCache().getClampToEdge(com.mojang.renderpearl.api.textures.FilterMode.LINEAR);}}
