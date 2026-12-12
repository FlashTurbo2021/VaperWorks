package com.createfly.vaporworks.clientonly.mixin;

import com.createfly.vaporworks.client.PhoneHandDisplay;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.GameRenderState;
import net.minecraft.client.renderer.state.WindowRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(GuiRenderer.class)
abstract class PhoneHandGuiRendererMixin {
    @Redirect(method = "draw", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GameRenderer;mainRenderTarget()Lcom/mojang/blaze3d/pipeline/RenderTarget;"))
    private RenderTarget vaporworks$target(GameRenderer renderer) {
        return PhoneHandDisplay.guiTarget(renderer.mainRenderTarget());
    }

    @Redirect(method = {"draw", "enableScissor", "getGuiScaleInvalidatingItemAtlasIfChanged", "preparePictureInPicture"},
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/state/GameRenderState;windowRenderState:Lnet/minecraft/client/renderer/state/WindowRenderState;"))
    private WindowRenderState vaporworks$dimensions(GameRenderState state) {
        return PhoneHandDisplay.guiWindow(state.windowRenderState);
    }
}
