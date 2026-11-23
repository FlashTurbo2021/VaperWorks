package com.createfly.vaporworks.clientonly.mixin;
import com.createfly.vaporworks.clientonly.ClientVisualToken;
import com.createfly.vaporworks.clientonly.VisualEffectSettings;
import com.mojang.renderpearl.api.buffers.*;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostPass;
import org.lwjgl.system.MemoryStack;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.Map;

/** Touches only our named uniform block. Minecraft owns and closes the buffers on reload/shutdown. */
@Mixin(PostPass.class)
public class VisualIntensityMixin {
    @Shadow @Final private Map<String,GpuBuffer> customUniforms;
    @Inject(method="<init>",at=@At("RETURN"))
    private void vaporworks$mutableUniform(CallbackInfo ci){
        var bb=customUniforms.get("VaporworksVisualIntensity");
        if(bb!=null){customUniforms.put("VaporworksVisualIntensity",RenderSystem.getDevice().createBuffer(()->"Vaporworks visual intensity",GpuBuffer.USAGE_UNIFORM|GpuBuffer.USAGE_COPY_DST,16L));bb.close();}
        var original=customUniforms.get("VaporworksVisualToken");if(original==null)return;
        var buffer=RenderSystem.getDevice().createBuffer(()->"Vaporworks visual_token",GpuBuffer.USAGE_UNIFORM|GpuBuffer.USAGE_COPY_DST,32L);
        customUniforms.put("VaporworksVisualToken",buffer);original.close();
    }
    @Inject(method="addToFrame",at=@At("HEAD"))
    private void vaporworks$update(CallbackInfo ci){
        var bb=customUniforms.get("VaporworksVisualIntensity");
        if(bb!=null)try(var stack=MemoryStack.stackPush()){
            var mc=Minecraft.getInstance();
            float time=mc.level==null?0:((mc.level.getGameTime()%24000)+mc.getDeltaTracker().getGameTimeDeltaPartialTick(false))/24000f;
            var data=stack.malloc(16);data.putFloat(VisualEffectSettings.renderIntensity()).putFloat(time).putFloat(0).putFloat(0).flip();
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(bb.slice(),data);VisualEffectSettings.renderedPasses++;
        }
        var buffer=customUniforms.get("VaporworksVisualToken");if(buffer==null)return;
        int color=ClientVisualToken.color();float strength=ClientVisualToken.strength();
        try(var stack=MemoryStack.stackPush()){
            var data=stack.malloc(32);
            data.putFloat(((color>>16)&255)/255f).putFloat(((color>>8)&255)/255f).putFloat((color&255)/255f).putFloat(strength);
            data.putFloat(ClientVisualToken.time(Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false))).putFloat(0).putFloat(0).putFloat(0).flip();
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(),data);
        }
    }
}
