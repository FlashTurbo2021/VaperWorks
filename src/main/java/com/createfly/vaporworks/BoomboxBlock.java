package com.createfly.vaporworks;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
public final class BoomboxBlock extends BaseEntityBlock {
 public static final EnumProperty<Direction> FACING=BlockStateProperties.HORIZONTAL_FACING;
 public BoomboxBlock(BlockBehaviour.Properties p){super(p);registerDefaultState(stateDefinition.any().setValue(FACING,Direction.NORTH));}
 protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState>b){b.add(FACING);}
 protected VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){return s.getValue(FACING).getAxis()==Direction.Axis.Z?Block.box(1,0,4,15,10,12):Block.box(4,0,1,12,10,15);}
 public BlockEntity newBlockEntity(BlockPos p,BlockState s){return new BoomboxBlockEntity(p,s);}
 public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l,BlockState s,BlockEntityType<T> t){return l.isClientSide()?null:createTickerHelper(t,BoomboxContent.ENTITY,BoomboxBlockEntity::tick);}
 protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos pos,Player p,BlockHitResult hit){return interact(s,l,pos,p,InteractionHand.MAIN_HAND,hit);}
 protected InteractionResult useItemOn(ItemStack stack,BlockState s,Level l,BlockPos pos,Player p,InteractionHand hand,BlockHitResult hit){return interact(s,l,pos,p,hand,hit);}
 private InteractionResult interact(BlockState s,Level l,BlockPos pos,Player p,InteractionHand hand,BlockHitResult hit){
  if(!(l.getBlockEntity(pos) instanceof BoomboxBlockEntity b))return InteractionResult.PASS;
  if(l.isClientSide())return InteractionResult.SUCCESS;
  if(!(p instanceof ServerPlayer sp)||!l.mayInteract(p,pos))return InteractionResult.FAIL;
  if(p.isShiftKeyDown()){
   if(p.getInventory().getFreeSlot()<0){p.sendOverlayMessage(net.minecraft.network.chat.Component.literal("Освободите место в инвентаре"));return InteractionResult.SUCCESS;}
   BoomboxService.detach(b.box);var item=b.box;b.box=ItemStack.EMPTY;p.getInventory().add(item);l.removeBlock(pos,false);return InteractionResult.SUCCESS;
  }
  var held=p.getItemInHand(hand);
  if(BoomboxItem.isDisc(held)&&BoomboxItem.discs(b.box).stream().anyMatch(ItemStack::isEmpty)){
   var records=BoomboxItem.discs(b.box);int slot=0;while(!records.get(slot).isEmpty())slot++;BoomboxItem.selected(b.box,slot);BoomboxService.detach(b.box);BoomboxItem.disc(b.box,held);held.consume(1,p);BoomboxItem.elapsed(b.box,0);BoomboxItem.playing(b.box,true);net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,b.box,t->t.putBoolean("boombox_paused",false));BoomboxItem.press(b.box,l.getGameTime(),"eject");
  }else{
   // Three physical keys: left power, centre pause, right eject, in model-local coordinates.
   double x=hit.getLocation().x-pos.getX(),z=hit.getLocation().z-pos.getZ();double key=switch(s.getValue(FACING)){case SOUTH->1-x;case WEST->1-z;case EAST->z;default->x;};
   double height=hit.getLocation().y-pos.getY();boolean keys=height>=.25&&height<=.36&&key>=.39&&key<=.61;
   if(!keys){BoomboxInventory.open(sp,b.box,()->!b.isRemoved()&&b.getLevel()==sp.level()&&sp.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(pos))<=64,b::changed);return InteractionResult.SUCCESS;}
   BoomboxService.control(sp,b.box,keys?(key<7.25/16?"power":key>=8.25/16?"eject":"pause"):"pause",0);
  }b.changed();return InteractionResult.SUCCESS;
 }
 @Override protected void onExplosionHit(BlockState state,net.minecraft.server.level.ServerLevel level,BlockPos pos,Explosion explosion,java.util.function.BiConsumer<ItemStack,BlockPos> drop){
  if(level.getBlockEntity(pos) instanceof BoomboxBlockEntity b&&!b.box.isEmpty()){BoomboxService.detach(b.box);drop.accept(b.box,pos);b.box=ItemStack.EMPTY;}
  super.onExplosionHit(state,level,pos,explosion,drop);
 }
 @Override public BlockState playerWillDestroy(Level l,BlockPos pos,BlockState s,Player p){
  if(!l.isClientSide()&&l.getBlockEntity(pos) instanceof BoomboxBlockEntity b&&!b.box.isEmpty()){BoomboxService.detach(b.box);Block.popResource(l,pos,b.box);b.box=ItemStack.EMPTY;}
  return super.playerWillDestroy(l,pos,s,p);
 }
}
