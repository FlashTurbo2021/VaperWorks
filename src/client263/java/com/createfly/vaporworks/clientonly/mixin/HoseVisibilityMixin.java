package com.createfly.vaporworks.clientonly.mixin;
import com.createfly.vaporworks.clientonly.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
/** A hose may cross the camera even when the frame anchoring it is behind the player. */
@Mixin(EntityRenderer.class)
public class HoseVisibilityMixin {
    @Inject(method="shouldRender",at=@At("HEAD"),cancellable=true)
    private void vaporworks$hose(Entity entity,Frustum frustum,double x,double y,double z,float partialTick,CallbackInfoReturnable<Boolean> ci){
        if(!(entity instanceof ItemFrame frame))return;var pos=HookahMarkers.stand(frame.getUUID());var mc=Minecraft.getInstance();
        if(pos!=null&&mc.player!=null&&mc.player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(pos))<=64)ci.setReturnValue(true);
    }
}
