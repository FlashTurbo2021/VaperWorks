package com.createfly.vaporworks.clientonly;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** A real renamed-item preview, using the same resolver as inventory models. */
public final class RenameModelButton extends Button {
    public ItemStack preview=ItemStack.EMPTY;
    public boolean selected;
    public RenameModelButton(int x,int y,OnPress action){super(x,y,24,24,Component.empty(),action,DEFAULT_NARRATION);}
    @Override protected void extractContents(GuiGraphicsExtractor g,int mouseX,int mouseY,float partial){
        int x=getX(),y=getY();
        g.fill(x,y,x+24,y+24,selected?0xff7397b8:isHoveredOrFocused()?0xff747b83:0xff363a40);
        g.fill(x+1,y+1,x+23,y+23,selected?0xff344a60:0xff25282d);
        if(!preview.isEmpty())g.item(preview,x+4,y+4);
    }
}
