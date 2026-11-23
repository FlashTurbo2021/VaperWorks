package com.createfly.vaporworks.clientonly.mixin;
import com.createfly.vaporworks.clientonly.HookahMarkers;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
/** Sodium meshes its own LevelSlice instead of vanilla RenderSectionRegion. */
@Pseudo
@Mixin(targets="net.caffeinemc.mods.sodium.client.world.LevelSlice",remap=false)
public class SodiumSliceMixin {
    @Inject(target=@Desc(value="getBlockState",args={int.class,int.class,int.class},ret=BlockState.class),at=@At("RETURN"),remap=false,cancellable=true)
    private void vaporworks$hideStand(int x,int y,int z,CallbackInfoReturnable<BlockState> ci){
        if(ci.getReturnValue().is(Blocks.BREWING_STAND)&&HookahMarkers.markers.containsKey(new BlockPos(x,y,z))){HookahMarkers.hidden++;ci.setReturnValue(Blocks.AIR.defaultBlockState());}
    }
}
