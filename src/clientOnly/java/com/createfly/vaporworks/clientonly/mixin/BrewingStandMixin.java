package com.createfly.vaporworks.clientonly.mixin;
import com.createfly.vaporworks.clientonly.HookahMarkers;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
/** Only the render-region snapshot changes; world physics and vanilla interactions stay authoritative. */
@Mixin(RenderSectionRegion.class)
public class BrewingStandMixin {
    @Inject(method="getBlockState",at=@At("RETURN"),cancellable=true)
    private void vaporworks$hideStand(BlockPos pos,CallbackInfoReturnable<BlockState> ci){
        if(ci.getReturnValue().is(Blocks.BREWING_STAND)&&HookahMarkers.markers.containsKey(pos)){
            HookahMarkers.hidden++;ci.setReturnValue(Blocks.AIR.defaultBlockState());
        }
    }
}
