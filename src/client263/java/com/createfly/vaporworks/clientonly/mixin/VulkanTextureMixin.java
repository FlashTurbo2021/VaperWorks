package com.createfly.vaporworks.clientonly.mixin;

import com.createfly.vaporworks.clientonly.VulkanTextureUploads;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TextureAtlas.class)
public class VulkanTextureMixin {
    @Inject(method="uploadAnimationFrames",at=@At("HEAD"),cancellable=true)
    private void vaporworks$waitForSwapchain(CallbackInfo ci){
        if(VulkanTextureUploads.deferUpload())ci.cancel();
    }
}
