package com.createfly.vaporworks.clientonly.mixin;

import com.createfly.vaporworks.clientonly.VulkanTextureUploads;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.nio.IntBuffer;

@Pseudo
@Mixin(targets="net.vulkanmod.vulkan.Renderer",remap=false)
public class VulkanRendererMixin {
    @Redirect(method="beginFrame",at=@At(value="INVOKE",target="Lorg/lwjgl/vulkan/KHRSwapchain;vkAcquireNextImageKHR(Lorg/lwjgl/vulkan/VkDevice;JJJJLjava/nio/IntBuffer;)I"),remap=false)
    private int vaporworks$acquire(@Coerce Object device,long chain,long timeout,long semaphore,long fence,IntBuffer image){
        return VulkanTextureUploads.acquireImage(device,chain,timeout,semaphore,fence,image);
    }

    @Inject(method="beginFrame",at=@At(value="INVOKE",target="Lnet/vulkanmod/vulkan/Renderer;beginMainRenderPass(Lorg/lwjgl/system/MemoryStack;)V"),cancellable=true,remap=false)
    private void vaporworks$restartUnacquiredFrame(CallbackInfo ci){
        if(VulkanTextureUploads.restartBeforeMainPass()){
            // Cancellation returns before beginFrame's try-with-resources epilogue.
            org.lwjgl.system.MemoryStack.stackGet().pop();
            ci.cancel();
        }
    }
}
