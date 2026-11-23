package com.createfly.vaporworks.clientonly.mixin;

import com.createfly.vaporworks.clientonly.HookahHoses;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;

@Mixin(GameRenderer.class)
abstract class HoseProjectionMixin {
    @Shadow @Final private Camera mainCamera;
    @Shadow private float getFov(Camera camera,float partial,boolean world){throw new AssertionError();}

    @ModifyArg(method="renderLevel",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/PerspectiveProjectionMatrixBuffer;getBuffer(Lorg/joml/Matrix4f;)Lcom/mojang/blaze3d/buffers/GpuBufferSlice;"))
    private Matrix4f vaporworks$captureWorldProjection(Matrix4f matrix){
        HookahHoses.worldProjection(matrix);
        return matrix;
    }

    @Inject(method="renderItemInHand",at=@At("HEAD"))
    private void vaporworks$captureHandFov(float partial,boolean sleeping,Matrix4f view,CallbackInfo ci){
        HookahHoses.handFov(getFov(mainCamera,partial,false));
    }
}
