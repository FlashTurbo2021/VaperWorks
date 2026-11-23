package com.createfly.vaporworks.clientonly;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.level.block.Blocks;
import java.util.*;

/** Immutable snapshot also read by chunk meshing workers. Marker names are vanilla-synchronized. */
public final class HookahMarkers {
    public record Marker(UUID frame,Catalog.Device device){}
    public static volatile int extracted,rendered,hidden;
    public static volatile Map<BlockPos,Marker> markers=Map.of();
    private static Object level;private static int ticks;
    public static void tick(Minecraft mc){
        if(mc.level!=level){markers=Map.of();level=mc.level;ticks=0;}
        if(mc.level==null||mc.player==null||++ticks%10!=0)return;
        Map<BlockPos,Marker> next=new HashMap<>();
        for(var entity:mc.level.entitiesForRendering()){
            if(!(entity instanceof ItemFrame frame)||frame.distanceToSqr(mc.player)>48*48)continue;
            var d=ClientMod.device(frame.getItem());if(d==null||!d.model().kind().equals("hookah"))continue;
            BlockPos best=null;double distance=4;
            for(BlockPos pos:BlockPos.betweenClosed(frame.blockPosition().offset(-2,-2,-2),frame.blockPosition().offset(2,2,2))){
                if(!mc.level.getBlockState(pos).is(Blocks.BREWING_STAND))continue;
                double v=frame.position().distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(pos));if(v<distance){distance=v;best=pos.immutable();}
            }
            if(best!=null){var existing=next.get(best);if(existing==null||frame.getUUID().compareTo(existing.frame)<0)next.put(best,new Marker(frame.getUUID(),d));}
        }
        var old=markers;markers=Map.copyOf(next);
        Set<BlockPos> changed=new HashSet<>(old.keySet());changed.addAll(next.keySet());
        for(BlockPos pos:changed)if(!Objects.equals(old.get(pos),next.get(pos)))mc.levelExtractor.setBlocksDirty(pos.getX()-1,pos.getY()-1,pos.getZ()-1,pos.getX()+1,pos.getY()+2,pos.getZ()+1);
    }
    public static BlockPos stand(UUID frame){for(var e:markers.entrySet())if(e.getValue().frame.equals(frame))return e.getKey();return null;}
    private HookahMarkers(){}
}
