package com.createfly.vaporworks.clientonly.mixin;
import com.createfly.vaporworks.clientonly.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.ItemFrameRenderer;
import net.minecraft.client.renderer.entity.state.ItemFrameRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.core.BlockPos;
import com.mojang.blaze3d.vertex.PoseStack;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.*;
@Mixin(ItemFrameRenderer.class)
public class FrameMixin {
    @Unique private final Map<ItemFrameRenderState,BlockPos> vaporworks$stands=new WeakHashMap<>();
    @Unique private final Map<ItemFrameRenderState,List<List<net.minecraft.world.phys.Vec3>>> vaporworks$ends=new WeakHashMap<>();
    @Inject(method="extractRenderState(Lnet/minecraft/world/entity/decoration/ItemFrame;Lnet/minecraft/client/renderer/entity/state/ItemFrameRenderState;F)V",at=@At("RETURN"))
    private void vaporworks$extract(ItemFrame frame,ItemFrameRenderState state,float dt,CallbackInfo ci){
        BlockPos stand=HookahMarkers.stand(frame.getUUID());
        if(stand==null){vaporworks$stands.remove(state);return;}
        vaporworks$ends.put(state,HookahHoses.paths(stand,dt,new net.minecraft.world.phys.Vec3(-frame.getDirection().getStepX()*.3,.25,-frame.getDirection().getStepZ()*.3)));
        HookahMarkers.extracted++;vaporworks$stands.put(state,stand);
        Minecraft.getInstance().getItemModelResolver().updateForNonLiving(state.item,frame.getItem(),ItemDisplayContext.NONE,frame);
    }
    @Inject(method="submit(Lnet/minecraft/client/renderer/entity/state/ItemFrameRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",at=@At("HEAD"),cancellable=true)
    private void vaporworks$vessel(ItemFrameRenderState state,PoseStack pose,SubmitNodeCollector collector,CameraRenderState camera,CallbackInfo ci){
        BlockPos stand=vaporworks$stands.get(state);if(stand==null)return;
        HookahMarkers.rendered++;pose.pushPose();pose.translate(stand.getX()-state.x,stand.getY()-state.y,stand.getZ()-state.z);HookahHoses.submit(vaporworks$ends.getOrDefault(state,List.of()),state.lightCoords,pose,collector);pose.popPose();pose.pushPose();pose.translate(stand.getX()+.5-state.x-state.direction.getStepX()*.3,stand.getY()+.75-state.y,stand.getZ()+.5-state.z-state.direction.getStepZ()*.3);
        state.item.submit(pose,collector,state.lightCoords,net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,state.outlineColor);pose.popPose();ci.cancel();
    }
}
