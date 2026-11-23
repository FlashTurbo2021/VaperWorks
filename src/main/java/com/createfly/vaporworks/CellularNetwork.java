package com.createfly.vaporworks;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import java.util.*;

/** Persisted tower positions; querying coverage never loads remote chunks. Server thread only. */
public final class CellularNetwork {
    private static final AttachmentType<List<BlockPos>> TOWERS=AttachmentRegistry.<List<BlockPos>>builder()
        .persistent(BlockPos.CODEC.listOf()).buildAndRegister(Identifier.fromNamespaceAndPath(Vaporworks.ID,"cell_towers"));
    private record Sample(ServerLevel level,BlockPos position,long tick,int bars){}
    private static final Map<UUID,Sample> samples=new HashMap<>();
    public static void init(){}
    public static void register(ServerLevel level,BlockPos pos){
        var old=level.getAttachedOrElse(TOWERS,List.of());
        var state=CellTowerContent.structureState(level,pos);
        if(state==CellTowerContent.StructureState.UNLOADED)return;
        if(state==CellTowerContent.StructureState.INCOMPLETE){
            if(old.contains(pos)){var next=new ArrayList<>(old);next.remove(pos);level.setAttached(TOWERS,List.copyOf(next));samples.clear();}
            return;
        }
        if(old.contains(pos))return;
        var next=new ArrayList<>(old);next.add(pos.immutable());level.setAttached(TOWERS,List.copyOf(next));samples.clear();
    }
    public static int towerBars(double distance,boolean underground){
        if(distance>512)return 0;
        return Math.max(0,(distance<=128?4:distance<=256?3:distance<=384?2:1)-(underground?1:0));
    }
    public static int bytesPerTick(int bars){return switch(bars){case 4->13107;case 3->4915;case 2->1228;case 1->204;default->0;};}
    /** A weak link loses short groups of packets, yielding audible gaps without proximity leaks. */
    public static boolean transmit(int bars,long frame){return switch(bars){case 4->true;case 3->Math.floorMod(frame,100)>=4;case 2->Math.floorMod(frame,50)>=8;case 1->Math.floorMod(frame,50)>=20;default->false;};}
    public static int bars(ServerPlayer player){
        var level=(ServerLevel)player.level();var pos=player.blockPosition();long tick=level.getGameTime();var old=samples.get(player.getUUID());
        if(old!=null&&old.level==level&&old.position.equals(pos)&&tick>=old.tick&&tick-old.tick<20)return old.bars;
        int depth=Math.max(0,level.getHeight(Heightmap.Types.MOTION_BLOCKING,pos.getX(),pos.getZ())-pos.getY());
        boolean underground=depth>=12;
        int result=level.dimension().equals(Level.OVERWORLD)?(depth>=32?0:underground?1:2):0;
        var known=level.getAttachedOrElse(TOWERS,List.of());var valid=new ArrayList<BlockPos>();
        for(var tower:known){
            if(CellTowerContent.structureState(level,tower)==CellTowerContent.StructureState.INCOMPLETE)continue;
            valid.add(tower);result=Math.max(result,towerBars(Math.sqrt(pos.distSqr(tower)),underground));
        }
        if(valid.size()!=known.size())level.setAttached(TOWERS,List.copyOf(valid));
        if(player.isUnderWater())result=Math.max(0,result-1);
        samples.put(player.getUUID(),new Sample(level,pos,tick,result));return result;
    }
    public static void forget(UUID player){samples.remove(player);}
    public static void clear(){samples.clear();}
    private CellularNetwork(){}
}
