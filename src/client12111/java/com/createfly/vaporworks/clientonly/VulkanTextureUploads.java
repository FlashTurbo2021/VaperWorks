package com.createfly.vaporworks.clientonly;

import net.fabricmc.loader.api.FabricLoader;
import java.lang.reflect.Method;
import java.lang.reflect.Field;
import java.util.List;

/** Animation ticks run before VulkanMod begins (and repairs) the next frame. */
public final class VulkanTextureUploads {
    private VulkanTextureUploads() {}
    public static long deferredUploads;
    public static long recoveredFrames;
    private static boolean recovering;

    /** A world transition can invalidate the image after beginFrame, before vanilla clears MainTarget. */
    public static void recoverFrameIfNeeded(){
        Probe probe=OptionalVulkan.probe;
        if(probe==null||recovering)return;
        try{
            Object renderer=probe.instance.invoke(null);
            if(renderer==null)return;
            int index=(int)probe.index.invoke(null);
            int count=((List<?>)probe.images.invoke(probe.swapchain.invoke(renderer))).size();
            // With no surface images VulkanMod uses its separate offscreen framebuffer.
            if(count==0||validImageIndex(index,count))return;
            recovering=true;
            try{
                for(int attempt=0;attempt<8;attempt++){
                    probe.recreate.invoke(null);
                    // Do not submit/end commands referring to the invalid image. beginFrame's normal
                    // recreation path waits for GPU work, resets unsubmitted buffers and acquires anew.
                    probe.recursion.setInt(renderer,0);
                    probe.framebuffer.invoke(renderer,(Object)null);
                    probe.renderPass.invoke(renderer,(Object)null);
                    probe.begin.invoke(renderer);
                    int next=(int)probe.index.invoke(null);
                    int size=((List<?>)probe.images.invoke(probe.swapchain.invoke(renderer))).size();
                    if(size>0&&!validImageIndex(next,size)){
                        if(attempt==7)throw new IllegalStateException("Vulkan did not acquire an image after 8 recreations: "+next+" / "+size);
                        continue;
                    }
                    recoveredFrames++;
                    ClientMod.LOG.warn("Restarted Vulkan frame after invalid swapchain image {} / {}",index,count);
                    break;
                }
            }finally{recovering=false;}
        }catch(ReflectiveOperationException e){
            throw new IllegalStateException("Cannot restart invalid Vulkan frame",e);
        }
    }

    /** Called before command recording starts, including nested world-loading frames. */
    public static boolean restartBeforeMainPass(){
        Probe probe=OptionalVulkan.probe;
        if(probe==null)return false;
        try{
            Object renderer=probe.instance.invoke(null);
            int count=((List<?>)probe.images.invoke(probe.swapchain.invoke(renderer))).size();
            if(count==0||validImageIndex((int)probe.index.invoke(null),count))return false;
            recoverFrameIfNeeded();
            return true;
        }catch(ReflectiveOperationException e){throw new IllegalStateException("Cannot validate acquired Vulkan image",e);}
    }

    /** OUT_OF_DATE leaves pImageIndex undefined; never treat its stack memory as an acquired image. */
    public static int acquireImage(Object device,long chain,long timeout,long semaphore,long fence,java.nio.IntBuffer image){
        try{
            Class<?> vkDevice=Class.forName("org.lwjgl.vulkan.VkDevice");
            int result=(int)Class.forName("org.lwjgl.vulkan.KHRSwapchain").getMethod("vkAcquireNextImageKHR",vkDevice,long.class,long.class,long.class,long.class,java.nio.IntBuffer.class)
                .invoke(null,device,chain,timeout,semaphore,fence,image);
            if(result==-1000001004)image.put(0,-1);
            return result;
        }catch(ReflectiveOperationException e){throw new IllegalStateException("Cannot acquire Vulkan image",e);}
    }

    public static boolean validImageIndex(int index,int count){return index>=0&&index<count;}

    public static boolean deferUpload(){
        Probe probe=OptionalVulkan.probe;
        if(probe==null)return false;
        try{
            Object renderer=probe.instance.invoke(null);
            if(renderer==null)return false;
            Object chain=probe.swapchain.invoke(renderer);
            int index=(int)probe.index.invoke(null);
            int count=((List<?>)probe.images.invoke(chain)).size();
            if(validImageIndex(index,count))return false;
            // Do not clamp to another image: it has not been acquired and is unsafe to render into.
            // Let the normal beginFrame path recreate the swap chain before any further drawing.
            probe.recreate.invoke(null);
            if(deferredUploads++==0)ClientMod.LOG.warn("Deferring texture animation upload while Vulkan restores swapchain (image={}, count={})",index,count);
            return true;
        }catch(ReflectiveOperationException e){
            throw new IllegalStateException("Cannot inspect VulkanMod swapchain before texture upload",e);
        }
    }

    private static final class OptionalVulkan {
        private static final Probe probe=load();
        private static Probe load(){
            if(!FabricLoader.getInstance().isModLoaded("vulkanmod"))return null;
            try{
                Class<?> renderer=Class.forName("net.vulkanmod.vulkan.Renderer");
                Class<?> chain=Class.forName("net.vulkanmod.vulkan.framebuffer.SwapChain");
                Field recursion=renderer.getDeclaredField("recursion");recursion.setAccessible(true);
                return new Probe(renderer.getMethod("getInstance"),renderer.getMethod("getCurrentImage"),
                    renderer.getMethod("getSwapChain"),chain.getMethod("getImages"),renderer.getMethod("scheduleSwapChainUpdate"),renderer.getMethod("beginFrame"),recursion,
                    renderer.getMethod("setBoundFramebuffer",Class.forName("net.vulkanmod.vulkan.framebuffer.Framebuffer")),
                    renderer.getMethod("setBoundRenderPass",Class.forName("net.vulkanmod.vulkan.framebuffer.RenderPass")));
            }catch(ReflectiveOperationException e){
                ClientMod.LOG.warn("VulkanMod swapchain API unavailable; animation compatibility guard disabled",e);
                return null;
            }
        }
    }
    private record Probe(Method instance,Method index,Method swapchain,Method images,Method recreate,Method begin,Field recursion,Method framebuffer,Method renderPass){}
}
