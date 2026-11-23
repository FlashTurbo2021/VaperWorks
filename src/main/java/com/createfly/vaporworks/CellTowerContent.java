package com.createfly.vaporworks;

import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import java.util.Set;
import java.util.List;
import java.util.ArrayList;

public final class CellTowerContent {
    private static Identifier id(){return Identifier.fromNamespaceAndPath(Vaporworks.ID,"cell_tower");}
    public static final TowerBlock BLOCK=Registry.register(BuiltInRegistries.BLOCK,id(),new TowerBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK,id())).strength(3f).noOcclusion()));
    public static final BlockEntityType<TowerEntity> ENTITY=Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,id(),new BlockEntityType<>(TowerEntity::new,Set.of(BLOCK)));
    public static final BlockItem ITEM=Registry.register(BuiltInRegistries.ITEM,id(),new BlockItem(BLOCK,new Item.Properties().setId(ResourceKey.create(Registries.ITEM,id()))){
        @Override public void appendHoverText(ItemStack stack,Item.TooltipContext context,net.minecraft.world.item.component.TooltipDisplay display,java.util.function.Consumer<Component> tooltip,TooltipFlag flag){
            tooltip.accept(Component.literal("Требуется многоблочная вышка · покрытие 512 блоков"));
            tooltip.accept(Component.literal("ПКМ: проверка · Shift+ПКМ: пошаговая инструкция"));
        }
    });
    public static void init(){}
    public record Part(BlockPos offset, Block block) {}
    /** Controller is the centre of the 3x3 foundation; all offsets are relative to it. */
    public static List<Part> structure(){
        var parts=new ArrayList<Part>();
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)
            if(x!=0||z!=0)parts.add(new Part(new BlockPos(x,0,z),Blocks.SMOOTH_STONE));
        for(int y=1;y<=4;y++)parts.add(new Part(new BlockPos(0,y,0),Blocks.IRON_BARS));
        for(var direction:net.minecraft.core.Direction.Plane.HORIZONTAL)
            parts.add(new Part(new BlockPos(direction.getStepX(),4,direction.getStepZ()),Blocks.IRON_BARS));
        parts.add(new Part(new BlockPos(0,5,0),Blocks.LIGHTNING_ROD.weathering().unaffected()));
        return List.copyOf(parts);
    }
    public static String missing(ServerLevel level,BlockPos base){
        for(var part:structure()){
            BlockPos pos=base.offset(part.offset());
            if(!level.hasChunkAt(pos))return "Часть вышки находится вне загруженных чанков";
            if(!(part.offset().getY()==5?Blocks.LIGHTNING_ROD.asList().contains(level.getBlockState(pos).getBlock()):level.getBlockState(pos).is(part.block())))
                return "Поставьте "+part.block().getName().getString()+" в X="+pos.getX()+", Y="+pos.getY()+", Z="+pos.getZ()+" ("+placement(part.offset())+")";
        }
        return "";
    }
    private static String placement(BlockPos offset){
        var directions=new ArrayList<String>();
        if(offset.getY()>0)directions.add("выше контроллера на "+offset.getY());
        else directions.add("на уровне контроллера");
        if(offset.getX()!=0)directions.add(offset.getX()>0?"1 блок на восток":"1 блок на запад");
        if(offset.getZ()!=0)directions.add(offset.getZ()>0?"1 блок на юг":"1 блок на север");
        return String.join(", ",directions);
    }
    private static void guide(Player player){
        String[] lines={
            "§6Вышка: 6 слоёв, считая основание",
            "§e1. Основание: §fпоставьте контроллер. Вокруг него на том же уровне — 8 блоков гладкого камня: получится квадрат 3×3 без дыр.",
            "§e2. Столб: §fна верх контроллера поставьте 4 железных прута друг на друга.",
            "§e3. Крест: §fк самому верхнему пруту добавьте ещё 4 прута сбоку: север, юг, запад, восток. Все пять прутьев креста — на одном уровне.",
            "§e4. Верхушка: §fна центральный прут креста поставьте 1 громоотвод, остриём вверх.",
            "§7Нужно: контроллер ×1, гладкий камень ×8, железные прутья ×8, громоотвод ×1. ПКМ — проверить; Shift+ПКМ — эта инструкция."
        };
        for(String line:lines)player.sendSystemMessage(Component.literal(line));
    }
    public enum StructureState { COMPLETE, INCOMPLETE, UNLOADED }
    public static StructureState structureState(ServerLevel level,BlockPos base){
        if(!level.hasChunkAt(base))return StructureState.UNLOADED;
        if(!level.getBlockState(base).is(BLOCK))return StructureState.INCOMPLETE;
        for(var part:structure())if(!level.hasChunkAt(base.offset(part.offset())))return StructureState.UNLOADED;
        return missing(level,base).isEmpty()?StructureState.COMPLETE:StructureState.INCOMPLETE;
    }
    public static boolean complete(ServerLevel level,BlockPos base){
        return structureState(level,base)==StructureState.COMPLETE;
    }
    public static final class TowerBlock extends BaseEntityBlock {
        public static final net.minecraft.world.level.block.state.properties.EnumProperty<Direction> FACING=net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;
        TowerBlock(Properties p){super(p);registerDefaultState(stateDefinition.any().setValue(FACING,Direction.NORTH));}
        protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){builder.add(FACING);}
        public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context){return defaultBlockState().setValue(FACING,context.getHorizontalDirection().getOpposite());}
        public BlockState rotate(BlockState state,Rotation rotation){return state.setValue(FACING,rotation.rotate(state.getValue(FACING)));}
        public BlockState mirror(BlockState state,Mirror mirror){return rotate(state,mirror.getRotation(state.getValue(FACING)));}
        protected InteractionResult useItemOn(ItemStack stack,BlockState state,Level level,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
            boolean wrench=stack.is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,Identifier.fromNamespaceAndPath("c","tools/wrench")))
                ||BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(Identifier.fromNamespaceAndPath("create","wrench"));
            if(!wrench)return InteractionResult.TRY_WITH_EMPTY_HAND;
            if(!player.mayBuild()||!level.mayInteract(player,pos))return InteractionResult.FAIL;
            if(!level.isClientSide())level.setBlockAndUpdate(pos,rotate(state,Rotation.CLOCKWISE_90));
            return InteractionResult.SUCCESS;
        }
        protected VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){return s.getValue(FACING).getAxis()==Direction.Axis.Z?Block.box(3,0,4,13,16,12):Block.box(4,0,3,12,16,13);}
        public BlockEntity newBlockEntity(BlockPos p,BlockState s){return new TowerEntity(p,s);}
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l,BlockState s,BlockEntityType<T> t){return l.isClientSide()?null:createTickerHelper(t,ENTITY,(world,pos,state,entity)->{if(world.getGameTime()%20==0)CellularNetwork.register((ServerLevel)world,pos);});}
        protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos pos,Player p,BlockHitResult hit){
            if(l instanceof ServerLevel server){
                CellularNetwork.register(server,pos);
                String problem=missing(server,pos);
                p.sendSystemMessage(Component.literal(problem.isEmpty()?"Вышка работает · радиус 512 блоков · полный сигнал до 128 блоков":"Вышка не собрана · "+problem));
                if(p.isShiftKeyDown())guide(p);
                else p.sendSystemMessage(Component.literal("§7Shift+ПКМ по контроллеру — инструкция по шагам."));
            }
            return InteractionResult.SUCCESS;
        }
    }
    public static final class TowerEntity extends BlockEntity {TowerEntity(BlockPos pos,BlockState state){super(ENTITY,pos,state);}}
    private CellTowerContent(){}
}
