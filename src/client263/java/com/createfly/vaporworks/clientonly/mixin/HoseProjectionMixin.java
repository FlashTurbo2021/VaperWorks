package com.createfly.vaporworks.clientonly.mixin;

import com.createfly.vaporworks.clientonly.HookahHoses;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;

@Mixin(GameRenderer.class)
abstract class HoseProjectionMixin {
    @ModifyArg(method="renderLevel",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/ProjectionMatrixBuffer;getBuffer(Lorg/joml/Matrix4f;)Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;"))
    private Matrix4f vaporworks$captureWorldProjection(Matrix4f matrix){
        HookahHoses.worldProjection(matrix);
        return matrix;
    }

    @Inject(method="renderItemInHand",at=@At("HEAD"))
    private void vaporworks$captureHandFov(CameraRenderState camera,PlayerRenderState player,GpuTextureView target,CallbackInfo ci){
        HookahHoses.handFov(camera.hudFov);
    }
}
