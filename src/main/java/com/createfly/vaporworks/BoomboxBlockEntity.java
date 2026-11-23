package com.createfly.vaporworks;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.*;
public final class BoomboxBlockEntity extends BlockEntity {
 public ItemStack box=ItemStack.EMPTY;
 public BoomboxBlockEntity(BlockPos p,BlockState s){super(BoomboxContent.ENTITY,p,s);}
 protected void saveAdditional(ValueOutput o){super.saveAdditional(o);if(!box.isEmpty())o.store("box",ItemStack.CODEC,box);}
 protected void loadAdditional(ValueInput i){super.loadAdditional(i);box=i.read("box",ItemStack.CODEC).filter(s->s.is(Vaporworks.BOOMBOX)).orElse(ItemStack.EMPTY);}
 public CompoundTag getUpdateTag(HolderLookup.Provider r){return saveCustomOnly(r);}
 public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
 public void changed(){setChanged();if(level!=null&&!level.isClientSide())level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),3);}
 public static void tick(Level l,BlockPos p,BlockState s,BoomboxBlockEntity b){if(!l.isClientSide()&&!b.box.isEmpty()){BoomboxService.tickPlaced(b);if(l.getGameTime()%20==0)b.changed();}}
 @Override public void setRemoved(){if(level!=null&&!level.isClientSide())BoomboxService.detach(box);super.setRemoved();}
}
