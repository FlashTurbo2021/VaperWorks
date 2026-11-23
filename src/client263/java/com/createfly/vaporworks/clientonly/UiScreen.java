package com.createfly.vaporworks.clientonly;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.*;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.GuiGraphicsExtractor;
public abstract class UiScreen extends Screen {
    protected UiScreen(String title){super(Component.literal(title));}
    protected Button button(String text,int x,int y,int w,Runnable action){return addRenderableWidget(Button.builder(Component.literal(text),b->action.run()).bounds(x,y,w,20).build());}
    protected EditBox input(String hint,int x,int y,int w){var b=addRenderableWidget(new EditBox(font,x,y,w,20,Component.literal(hint)));b.setMaxLength(2000);b.setHint(Component.literal(hint));return b;}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int x,int y,float dt){g.fill(0,0,width,height,0xf018202b);g.text(font,title,12,10,0xffeef6ff);super.extractRenderState(g,x,y,dt);}
}
