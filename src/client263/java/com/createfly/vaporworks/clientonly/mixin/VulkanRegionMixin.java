package com.createfly.vaporworks.clientonly.mixin;
import com.createfly.vaporworks.clientonly.HookahMarkers;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Pseudo
@Mixin(targets="net.vulkanmod.render.chunk.build.RenderRegion",remap=false)
public class VulkanRegionMixin {
    @Inject(method={"getBlockState","method_8320"},at=@At("RETURN"),remap=false,cancellable=true)
    private void vaporworks$hideStand(BlockPos pos,CallbackInfoReturnable<BlockState> ci){
        if(ci.getReturnValue().is(Blocks.BREWING_STAND)&&HookahMarkers.markers.containsKey(pos)){HookahMarkers.hidden++;ci.setReturnValue(Blocks.AIR.defaultBlockState());}
    }
}
