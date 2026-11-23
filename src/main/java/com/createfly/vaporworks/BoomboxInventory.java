package com.createfly.vaporworks;

import java.util.function.BooleanSupplier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

/** The stack remains the authoritative inventory; the open menu never owns a second copy. */
public final class BoomboxInventory {
 public static void open(ServerPlayer player,ItemStack box,BooleanSupplier valid,Runnable changed){
  player.openMenu(new SimpleMenuProvider((id,inventory,p)->menu(id,inventory,box,valid,changed),Component.literal("Бумбокс")));
 }
 static BoomboxMenu menu(int id,net.minecraft.world.entity.player.Inventory inventory,ItemStack box,BooleanSupplier valid,Runnable changed){
   var contents=new SimpleContainer(BoomboxItem.SLOTS){
    boolean ready;
    void refresh(){
     var live=BoomboxItem.discs(box);ready=false;
     for(int i=0;i<BoomboxItem.SLOTS;i++)if(!ItemStack.matches(getItem(i),live.get(i)))setItem(i,live.get(i));
     ready=true;
    }
    @Override public void setChanged(){super.setChanged();if(ready)save(this,box,changed);}
    @Override public boolean stillValid(Player p){return valid.getAsBoolean();}
    @Override public int getMaxStackSize(){return 1;}
   };
   var records=BoomboxItem.discs(box);
   for(int i=0;i<records.size();i++)contents.setItem(i,records.get(i));
   contents.ready=true;
   return new BoomboxMenu(id,inventory,contents){
    @Override public boolean clickMenuButton(Player p,int button){
     if(!(p instanceof ServerPlayer server)||!valid.getAsBoolean()||button<0||button>2)return false;
     contents.refresh();
     String result=BoomboxService.control(server,box,new String[]{"previous",BoomboxItem.playing(box)?"stop":"pause","next"}[button],0);
     if(!result.isEmpty())server.sendOverlayMessage(Component.literal(result));
     changed.run();broadcastChanges();return true;
    }
    {for(int i=0;i<BoomboxItem.SLOTS;i++){var slot=slots.get(i);var replacement=new Slot(contents,i,slot.x,slot.y){
     @Override public boolean mayPlace(ItemStack item){return BoomboxItem.isDisc(item);}
     @Override public int getMaxStackSize(){return 1;}
    };replacement.index=i;slots.set(i,replacement);}}
    @Override public void clicked(int slot,int button,ContainerInput type,Player p){
     if(!valid.getAsBoolean())return;
     contents.refresh();
     if(slot>=0&&slot<slots.size()&&slots.get(slot).getItem()==box)return;
     if(type==ContainerInput.SWAP&&p.getInventory().getItem(button)==box)return;
     super.clicked(slot,button,type,p);
    }
    @Override public void broadcastChanges(){contents.refresh();super.broadcastChanges();}
    @Override public ItemStack quickMoveStack(Player p,int slot){contents.refresh();if(!valid.getAsBoolean()||slot<0||slot>=slots.size()||slots.get(slot).getItem()==box)return ItemStack.EMPTY;return super.quickMoveStack(p,slot);}
   };

 }
 private static void save(net.minecraft.world.Container c,ItemStack box,Runnable changed){
    var old=BoomboxItem.disc(box);var list=net.minecraft.core.NonNullList.withSize(BoomboxItem.SLOTS,ItemStack.EMPTY);
    for(int i=0;i<list.size();i++)list.set(i,c.getItem(i).copy());
    BoomboxItem.discs(box,list);
    if(!ItemStack.matches(old,BoomboxItem.disc(box))||BoomboxItem.disc(box).isEmpty()){BoomboxService.detach(box);BoomboxItem.elapsed(box,0);
     if(BoomboxItem.disc(box).isEmpty()){int next=BoomboxItem.next(box,1);if(next>=0)BoomboxItem.selected(box,next);else BoomboxItem.playing(box,false);}}
    changed.run();
 }
 private BoomboxInventory(){}
}
