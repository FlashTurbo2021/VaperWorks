package com.createfly.vaporworks.clientonly.mixin;
import com.createfly.vaporworks.clientonly.*;
import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import net.minecraft.client.Minecraft;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.*;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public class VisualTokenRenderMixin {
    @Shadow @Final private CrossFrameResourcePool resourcePool;
    @Inject(method="render",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/GameRenderer;renderLevel(Lnet/minecraft/client/DeltaTracker;)V",shift=At.Shift.AFTER))
    private void vaporworks$visual_token(DeltaTracker tracker,boolean renderLevel,CallbackInfo ci){
        if(ClientVisualToken.strength()<=0)return;
        var mc=Minecraft.getInstance();
        var chain=mc.getShaderManager().getPostChain(Identifier.fromNamespaceAndPath("vaporworks","visual_token"),LevelTargetBundle.MAIN_TARGETS);
        if(chain!=null){chain.process(mc.getMainRenderTarget(),resourcePool);ClientVisualToken.renderedFrames++;}
    }
}
