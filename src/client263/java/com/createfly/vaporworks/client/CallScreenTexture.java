package com.createfly.vaporworks.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;

/** Exposes the current camera attachment to the first-person handset material. */
public final class CallScreenTexture extends AbstractTexture {
    public static final Identifier ID = Identifier.fromNamespaceAndPath("vaporworks", "item/call_screen");
    private static final Identifier STANDBY = Identifier.fromNamespaceAndPath(
            "vaporworks", "textures/item/phone_case_black.png");
    private static CallScreenTexture binding;
    private static float aspect = 1;

    private CallScreenTexture() {
        sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
    }

    static void bind(RenderTarget frame) {
        if (binding == null) {
            if (frame == null) return;
            binding = new CallScreenTexture();
            Minecraft.getInstance().getTextureManager().register(ID, binding);
        }
        if (frame == null) {
            // A hand render extracted before the mode changed can still use this material.
            var standby = Minecraft.getInstance().getTextureManager().getTexture(STANDBY);
            binding.texture = standby.getTexture();
            binding.textureView = standby.getTextureView();
        } else {
            binding.texture = frame.getColorTexture();
            binding.textureView = frame.getColorTextureView();
            aspect = (float) frame.width / frame.height;
        }
    }

    public static float aspect() { return aspect; }

    @Override public void close() {
        // The camera owns these attachments.
        texture = null;
        textureView = null;
        if (binding == this) binding = null;
    }
}
