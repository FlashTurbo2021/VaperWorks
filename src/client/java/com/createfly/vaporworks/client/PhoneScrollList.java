package com.createfly.vaporworks.client;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;

/** One clipped, smoothly scrolling list. Header and gesture bar never move with its rows. */
final class PhoneScrollList extends AbstractWidget {
    static final class Position {double offset,target;}
    record Row(String title,String detail,String icon,int color,String action,boolean enabled,Runnable press,String secondary,Runnable remove){}
    private final PhoneTheme theme;
    private final Position position;
    private final List<Row> rows;
    private final int rowHeight;
    private boolean balanced;
    PhoneScrollList balanced(){balanced=true;return this;}
    private double downY,startOffset;
    private boolean pressed,dragged;
    private long lastFrame;
    PhoneScrollList(int x,int y,int width,int height,PhoneTheme theme,Position position,List<Row> rows,int rowHeight){
        super(x,y,width,height,PhoneTheme.label("Список"));this.theme=theme;this.position=position;this.rows=rows;this.rowHeight=rowHeight;
    }
    private double limit(){return Math.max(0,rows.size()*rowHeight-8-getHeight());}
    private void clamp(){position.target=Math.clamp(position.target,0,limit());position.offset=Math.clamp(position.offset,0,limit());}
    @Override protected void extractWidgetRenderState(GuiGraphicsExtractor g,int mx,int my,float partial){
        clamp();long now=System.nanoTime();double dt=lastFrame==0?.016:Math.min(.1,(now-lastFrame)/1e9);lastFrame=now;
        position.offset+=(position.target-position.offset)*(1-Math.exp(-20*dt));
        var font=Minecraft.getInstance().font;
        g.enableScissor(getX(),getY(),getX()+getWidth(),getY()+getHeight());
        for(int i=0;i<rows.size();i++){
            int y=getY()+i*rowHeight-(int)Math.round(position.offset),h=rowHeight-8;
            if(y+h<=getY()||y>=getY()+getHeight())continue;var row=rows.get(i);
            PhoneButton.rounded(g,getX(),y,getWidth(),h,balanced?12:16,theme.card());
            int textX=getX()+12;
            if(!row.icon().isEmpty()){
                PhoneButton.appTile(g,row.icon(),row.color(),getX()+12,y+(row.action().isEmpty()?(h-32)/2:12),32,false);textX=getX()+56;
            }
            boolean centered=balanced||row.action().isEmpty();
            int titleY=centered?y+(h-(row.detail().isEmpty()?13:30))/2:y+12;
            PhoneTypography.draw(g,font,PhoneTheme.label(row.title()),textX,titleY,theme.text());
            if(!row.detail().isEmpty())PhoneTypography.draw(g,font,PhoneTheme.label(row.detail()),textX,centered?titleY+17:y+29,theme.muted());
            if(!row.action().isEmpty()){
                int gap=8,bw=row.secondary().isEmpty()?80:(getWidth()-24-gap)/2;int bx=getX()+getWidth()-12-bw,by=y+h-34;
                PhoneButton.rounded(g,bx,by,bw,24,12,row.enabled()?theme.accent():theme.surface());
                var label=PhoneTheme.label(row.action());PhoneTypography.draw(g,font,label,bx+(bw-font.width(label))/2,by+5,theme.onAccent());
                if(!row.secondary().isEmpty()){int sx=getX()+12;PhoneButton.rounded(g,sx,by,bw,24,12,theme.surface());var secondary=PhoneTheme.label(row.secondary());PhoneTypography.draw(g,font,secondary,sx+(bw-font.width(secondary))/2,by+5,theme.text());}
            }
        }
        g.disableScissor();
        if(limit()>0){int h=Math.max(24,(int)(getHeight()*(double)getHeight()/(rows.size()*rowHeight-8)));int y=getY()+(int)((getHeight()-h)*position.offset/limit());PhoneButton.rounded(g,getX()+getWidth()+4,y,2,h,1,(theme.accentText()&0xffffff)|0x88000000);}
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){if(!isMouseOver(x,y))return false;position.target=Math.clamp(position.target-vertical*42,0,limit());return true;}
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice){if(e.button()!=com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT||!isMouseOver(e.x(),e.y()))return false;pressed=true;dragged=false;downY=e.y();startOffset=position.offset;return true;}
    @Override public boolean mouseDragged(MouseButtonEvent e,double dx,double dy){if(!pressed)return false;if(Math.abs(e.y()-downY)>4)dragged=true;if(dragged)position.offset=position.target=Math.clamp(startOffset+downY-e.y(),0,limit());return true;}
    @Override public boolean mouseReleased(MouseButtonEvent e){
        if(!pressed)return false;pressed=false;if(dragged||!isMouseOver(e.x(),e.y()))return true;
        int index=(int)((e.y()-getY()+position.offset)/rowHeight);if(index<0||index>=rows.size())return true;var row=rows.get(index);
        double localY=e.y()-getY()+position.offset-index*rowHeight;
        if(row.action().isEmpty()){if(localY<rowHeight-8&&row.enabled())row.press().run();}
        else if(localY>=rowHeight-42&&localY<rowHeight-18){
            int bw=row.secondary().isEmpty()?80:(getWidth()-32)/2;
            if(e.x()>=getX()+getWidth()-12-bw&&e.x()<getX()+getWidth()-12&&row.enabled())row.press().run();
            else if(e.x()>=getX()+12&&e.x()<getX()+12+bw&&row.remove()!=null)row.remove().run();
        }return true;
    }
    @Override protected void updateWidgetNarration(NarrationElementOutput output){}
}
