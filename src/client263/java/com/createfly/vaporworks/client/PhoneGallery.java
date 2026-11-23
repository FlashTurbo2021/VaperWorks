package com.createfly.vaporworks.client;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;

/** Photo previews share the gallery and attachment picker. */
final class PhoneGallery extends AbstractWidget {
    record Entry(String id,Runnable press){}
    private final PhoneTheme theme;
    private final PhoneScrollList.Position position;
    private final List<Entry> entries;
    private boolean pressed,dragged;
    private double downY,startOffset;
    private long lastFrame;
    private static final int STEP=112;
    PhoneGallery(int x,int y,int w,int h,PhoneTheme theme,PhoneScrollList.Position position,List<Entry> entries){
        super(x,y,w,h,PhoneTheme.label("Фотографии"));this.theme=theme;this.position=position;this.entries=entries;
    }
    private double limit(){return Math.max(0,((entries.size()+1)/2)*STEP-8-getHeight());}
    @Override protected void extractWidgetRenderState(GuiGraphicsExtractor g,int mx,int my,float partial){
        position.target=Math.clamp(position.target,0,limit());position.offset=Math.clamp(position.offset,0,limit());
        long now=System.nanoTime();double dt=lastFrame==0?.016:Math.min(.1,(now-lastFrame)/1e9);lastFrame=now;
        position.offset+=(position.target-position.offset)*(1-Math.exp(-20*dt));
        var font=Minecraft.getInstance().font;int cell=(getWidth()-8)/2;
        g.enableScissor(getX(),getY(),getX()+getWidth(),getY()+getHeight());
        for(int i=0;i<entries.size();i++){
            int x=getX()+(i%2)*(cell+8),y=getY()+(i/2)*STEP-(int)Math.round(position.offset);
            if(y+STEP<=getY()||y>=getY()+getHeight())continue;
            PhoneButton.rounded(g,x,y,cell,STEP-8,12,theme.card());
            PhonePictureView.draw(g,font,entries.get(i).id(),x+4,y+4,cell-8,80);
            PhoneTypography.draw(g,font,PhoneTheme.label("Фото "+(i+1)),x+8,y+88,theme.text());
        }
        g.disableScissor();
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){if(!isMouseOver(x,y))return false;position.target=Math.clamp(position.target-vertical*42,0,limit());return true;}
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice){if(e.button()!=com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT||!isMouseOver(e.x(),e.y()))return false;pressed=true;dragged=false;downY=e.y();startOffset=position.offset;return true;}
    @Override public boolean mouseDragged(MouseButtonEvent e,double dx,double dy){if(!pressed)return false;if(Math.abs(e.y()-downY)>4)dragged=true;if(dragged)position.offset=position.target=Math.clamp(startOffset+downY-e.y(),0,limit());return true;}
    @Override public boolean mouseReleased(MouseButtonEvent e){
        if(!pressed)return false;pressed=false;if(dragged||!isMouseOver(e.x(),e.y()))return true;
        double x=e.x()-getX(),y=e.y()-getY()+position.offset;int cell=(getWidth()-8)/2,col=(int)(x/(cell+8)),row=(int)(y/STEP),i=row*2+col;
        if(col<2&&x-col*(cell+8)<cell&&y-row*STEP<STEP-8&&i>=0&&i<entries.size())entries.get(i).press().run();return true;
    }
    @Override protected void updateWidgetNarration(NarrationElementOutput output){}
}
