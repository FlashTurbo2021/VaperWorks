package com.createfly.vaporworks.clientonly.mixin;

import com.createfly.vaporworks.clientonly.VulkanTextureUploads;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="net.vulkanmod.vulkan.pass.DefaultMainPass",remap=false)
public class VulkanMainPassMixin {
    @Inject(method={"getColorAttachment","getColorAttachmentView"},at=@At("HEAD"),remap=false)
    private void vaporworks$restoreFrame(CallbackInfoReturnable<?> ci){
        VulkanTextureUploads.recoverFrameIfNeeded();
    }
}
