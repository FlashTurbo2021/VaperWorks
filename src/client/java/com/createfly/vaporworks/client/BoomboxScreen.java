package com.createfly.vaporworks.client;

import com.createfly.vaporworks.BoomboxMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class BoomboxScreen extends AbstractContainerScreen<BoomboxMenu> {
 public BoomboxScreen(BoomboxMenu menu,Inventory inventory,Component title){
  super(menu,inventory,title,176,161);inventoryLabelY=67;
 }
 @Override protected void init(){
  super.init();String[] labels={"Назад","Пуск/Стоп","Вперёд"};
  for(int i=0;i<labels.length;i++){final int action=i;
   addRenderableWidget(Button.builder(Component.literal(labels[i]),b->{
    if(minecraft.gameMode!=null)minecraft.gameMode.handleInventoryButtonClick(menu.containerId,action);
   }).bounds(leftPos+8+i*54,topPos+43,52,20).build());
  }
 }
 @Override public void extractBackground(GuiGraphicsExtractor g,int mx,int my,float partial){
  super.extractBackground(g,mx,my,partial);
  int x=leftPos,y=topPos;
  g.fill(x,y,x+imageWidth,y+imageHeight,0xff373737);
  g.fill(x+1,y+1,x+imageWidth-1,y+imageHeight-1,0xffeeeeee);
  g.fill(x+3,y+3,x+imageWidth-3,y+imageHeight-3,0xffc6c6c6);
  for(var slot:menu.slots){int sx=x+slot.x-1,sy=y+slot.y-1;
   g.fill(sx,sy,sx+18,sy+18,0xffffffff);
   g.fill(sx,sy,sx+17,sy+17,0xff373737);
   g.fill(sx+1,sy+1,sx+17,sy+17,0xff8b8b8b);
  }
 }
}
