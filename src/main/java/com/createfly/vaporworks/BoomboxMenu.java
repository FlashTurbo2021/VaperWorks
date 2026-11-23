package com.createfly.vaporworks;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.*;

/** Five record slots, with space below them for playback controls. */
public class BoomboxMenu extends HopperMenu {
 public BoomboxMenu(int id,Inventory inventory){this(id,inventory,new SimpleContainer(BoomboxItem.SLOTS));}
 public BoomboxMenu(int id,Inventory inventory,Container contents){
  super(id,inventory,contents);
  for(int i=BoomboxItem.SLOTS;i<slots.size();i++){
   var old=slots.get(i);var moved=new Slot(old.container,old.getContainerSlot(),old.x,old.y+28);moved.index=i;slots.set(i,moved);
  }
 }
 @Override public MenuType<?> getType(){return BoomboxContent.MENU;}
}
