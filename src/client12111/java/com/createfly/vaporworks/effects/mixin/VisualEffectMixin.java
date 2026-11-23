package com.createfly.vaporworks.effects.mixin;

import com.createfly.vaporworks.effects.VisualEffectsClient;
import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import net.minecraft.client.Minecraft;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.*;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Independent vanilla post chain: no OpenGL calls, no replacement of other mods' effects. */
@Mixin(GameRenderer.class)
public abstract class VisualEffectMixin {
    @Shadow @Final private CrossFrameResourcePool resourcePool;
    @Inject(method="render",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/GameRenderer;renderLevel(Lnet/minecraft/client/DeltaTracker;)V",shift=At.Shift.AFTER))
    private void vaporfx$visual(DeltaTracker tracker,boolean renderLevel,CallbackInfo ci) {
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null)return;
        String effect=VisualEffectsClient.state.effect();
        if(effect==null||com.createfly.vaporworks.clientonly.VisualEffectSettings.intensity()<=0)return;
        var chain=mc.getShaderManager().getPostChain(Identifier.fromNamespaceAndPath("vaporworks","vaporfx_"+effect),LevelTargetBundle.MAIN_TARGETS);
        if(chain!=null){VisualEffectsClient.renderedFrames++;chain.process(mc.getMainRenderTarget(),resourcePool);}
    }
}
