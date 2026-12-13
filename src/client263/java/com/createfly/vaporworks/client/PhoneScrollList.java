package com.createfly.vaporworks.client;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.KeyEvent;
import com.mojang.blaze3d.platform.InputConstants;

/** One clipped, smoothly scrolling list. Header and gesture bar never move with its rows. */
final class PhoneScrollList extends AbstractWidget {
    static final class Position {double offset,target;}
    record Row(String title,String detail,String icon,int color,String action,boolean enabled,Runnable press,String secondary,Runnable remove){}
    private final PhoneTheme theme;
    private final Position position;
    private final List<Row> rows;
    private final int rowHeight;
    private boolean balanced;
    private List<AbstractWidget> headers=List.of();
    private AbstractWidget headerDrag;
    PhoneScrollList headers(List<AbstractWidget> widgets){headers=List.copyOf(widgets);return this;}
    private int headerHeight(){return headers.size()*68;}
    private void positionHeaders(){for(int i=0;i<headers.size();i++){var h=headers.get(i);h.setX(getX());h.setY(getY()+i*68-(int)Math.round(position.offset));h.setWidth(getWidth());}}

    PhoneScrollList balanced(){balanced=true;return this;}
    private int selection=-1;
    private boolean secondarySelected;

    private boolean selectable(int index){
        if(index<headers.size()){
            var header=headers.get(index);
            return header.active&&header.visible;
        }
        var row=rows.get(index-headers.size());
        return row.enabled()||row.remove()!=null;
    }

    boolean hasSelectionTarget() {
        for (int i = 0; i < headers.size() + rows.size(); i++) if (selectable(i)) return true;
        return false;
    }

    record KeyboardFocus(int index, String title, boolean secondary) {}
    KeyboardFocus keyboardFocus() {
        return new KeyboardFocus(selection, selection < headers.size() ? null : rows.get(selection - headers.size()).title(),
                secondarySelected);
    }
    void restoreKeyboardFocus(KeyboardFocus focus) {
        if (focus == null) return;
        int index = focus.index();
        if (focus.title() != null) {
            for (int i = 0; i < rows.size(); i++) {
                if (!rows.get(i).title().equals(focus.title())) continue;
                index = i + headers.size();
                break;
            }
        }
        if (index >= 0 && select(index, 1) && selection >= headers.size()
                && focus.secondary() && rows.get(selection - headers.size()).remove() != null) secondarySelected = true;
        if (selection < 0) focusFirst();
    }

    boolean focusFirst(){return select(0,1);}

    private boolean select(int start,int step){
        for(int i=start;i>=0&&i<headers.size()+rows.size();i+=step){
            if(!selectable(i))continue;
            if(selection>=0&&selection<headers.size())headers.get(selection).setFocused(false);
            selection=i;
            secondarySelected=i>=headers.size()&&!rows.get(i-headers.size()).enabled();
            if(i<headers.size())headers.get(i).setFocused(true);
            int startY=i<headers.size()?i*68:headerHeight()+(i-headers.size())*rowHeight;
            int endY=startY+(i<headers.size()?68:rowHeight)-8;
            position.target=Math.clamp(position.target,Math.min(startY,endY-getHeight()),startY);
            clamp();
            return true;
        }
        return false;
    }

    @Override public void setFocused(boolean value){
        super.setFocused(value);
        if(!value&&selection>=0&&selection<headers.size())headers.get(selection).setFocused(false);
        if(!value){selection=-1;secondarySelected=false;}
    }

    @Override public net.minecraft.client.gui.ComponentPath nextFocusPath(
            net.minecraft.client.gui.navigation.FocusNavigationEvent event) {
        return hasSelectionTarget() ? super.nextFocusPath(event) : null;
    }

    @Override public boolean keyPressed(KeyEvent event){
        if(!(Minecraft.getInstance().gui.screen() instanceof PhoneScreen phone)||!phone.handDisplay())return false;
        int key=event.key();
        boolean confirm=key==InputConstants.KEY_RETURN||key==InputConstants.KEY_NUMPADENTER||key==InputConstants.KEY_SPACE;
        if(key==InputConstants.KEY_UP||key==InputConstants.KEY_DOWN){
            int step=key==InputConstants.KEY_UP?-1:1;
            return select(selection<0&&step<0?headers.size()+rows.size()-1:selection+step,step);
        }
        if(!confirm&&key!=InputConstants.KEY_LEFT&&key!=InputConstants.KEY_RIGHT)return false;
        if(selection<0)return focusFirst();
        if(selection<headers.size())return headers.get(selection).keyPressed(event);
        var row=rows.get(selection-headers.size());
        if(confirm){
            Runnable action=secondarySelected?row.remove():row.enabled()?row.press():null;
            if(action!=null)action.run();
            return action!=null;
        }
        if(row.remove()!=null&&row.enabled()){
            secondarySelected=key==InputConstants.KEY_LEFT;
            return true;
        }
        return false;
    }

    private double downY,startOffset;
    private boolean pressed,dragged;
    private long lastFrame;
    PhoneScrollList(int x,int y,int width,int height,PhoneTheme theme,Position position,List<Row> rows,int rowHeight){
        super(x,y,width,height,PhoneTheme.label("Список"));this.theme=theme;this.position=position;this.rows=rows;this.rowHeight=rowHeight;
    }
    private double limit(){return Math.max(0,headerHeight()+rows.size()*rowHeight-8-getHeight());}
    private void clamp(){position.target=Math.clamp(position.target,0,limit());position.offset=Math.clamp(position.offset,0,limit());}
    @Override protected void extractWidgetRenderState(GuiGraphicsExtractor g,int mx,int my,float partial){
        clamp();long now=System.nanoTime();double dt=lastFrame==0?.016:Math.min(.1,(now-lastFrame)/1e9);lastFrame=now;
        position.offset+=(position.target-position.offset)*(1-Math.exp(-20*dt));
        var font=Minecraft.getInstance().font;
        g.enableScissor(getX(),getY(),getX()+getWidth(),getY()+getHeight());
        positionHeaders();
        for(int i=0;i<headers.size();i++){
            var header=headers.get(i);
            if(header.getY()+header.getHeight()<=getY()||header.getY()>=getY()+getHeight())continue;
            header.extractRenderState(g,mx,my,partial);
            if(isFocused()&&selection==i)PhoneButton.focusRing(g,header.getX(),header.getY(),header.getWidth(),header.getHeight(),0xffd5e5ff);
        }
        for(int i=0;i<rows.size();i++){
            int y=getY()+headerHeight()+i*rowHeight-(int)Math.round(position.offset),h=rowHeight-8;
            if(y+h<=getY()||y>=getY()+getHeight())continue;var row=rows.get(i);
            PhoneButton.rounded(g,getX(),y,getWidth(),h,balanced?12:16,theme.card());
            int textX=getX()+12;
            if(!row.icon().isEmpty()){
                PhoneButton.appTile(g,row.icon(),row.color(),getX()+12,y+(row.action().isEmpty()?(h-32)/2:12),32,false);textX=getX()+56;
            }
            boolean centered=balanced||row.action().isEmpty();
            int titleY=centered?y+(h-(row.detail().isEmpty()?13:30))/2:y+12;
            if(row.icon().equals("music"))PhoneMarquee.draw(g,row.title(),textX,titleY,getX()+getWidth()-12-textX,theme.text());else PhoneTypography.draw(g,font,PhoneTheme.label(font.plainSubstrByWidth(row.title(),getX()+getWidth()-12-textX)),textX,titleY,theme.text());
            if(!row.detail().isEmpty())PhoneTypography.draw(g,font,PhoneTheme.label(font.plainSubstrByWidth(row.detail(),getX()+getWidth()-12-textX)),textX,centered?titleY+17:y+29,theme.muted());
            if(!row.action().isEmpty()){
                int gap=8,bw=row.secondary().isEmpty()?80:(getWidth()-24-gap)/2;int bx=getX()+getWidth()-12-bw,by=y+h-34;
                PhoneButton.rounded(g,bx,by,bw,24,12,row.enabled()?theme.accent():theme.surface());
                var label=PhoneTheme.label(row.action());PhoneTypography.draw(g,font,label,bx+(bw-font.width(label))/2,by+5,theme.onAccent());
                if(!row.secondary().isEmpty()){int sx=getX()+12;PhoneButton.rounded(g,sx,by,bw,24,12,theme.surface());var secondary=PhoneTheme.label(row.secondary());PhoneTypography.draw(g,font,secondary,sx+(bw-font.width(secondary))/2,by+5,theme.text());}
                if(isFocused()&&selection==i+headers.size())
                    PhoneButton.focusRing(g,secondarySelected?getX()+12:bx,by,bw,24,0xffd5e5ff);
            }else if(isFocused()&&selection==i+headers.size()){
                PhoneButton.focusRing(g,getX(),y,getWidth(),h,0xffd5e5ff);
            }
        }
        g.disableScissor();
        if(limit()>0){int h=Math.max(24,(int)(getHeight()*(double)getHeight()/(headerHeight()+rows.size()*rowHeight-8)));int y=getY()+(int)((getHeight()-h)*position.offset/limit());PhoneButton.rounded(g,getX()+getWidth()+4,y,2,h,1,(theme.accentText()&0xffffff)|0x88000000);}
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){if(!isMouseOver(x,y))return false;position.target=Math.clamp(position.target-vertical*42,0,limit());return true;}
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice){if(e.button()!=com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT||!isMouseOver(e.x(),e.y()))return false;positionHeaders();for(var header:headers)if(header.mouseClicked(e,twice)){headerDrag=header;return true;}pressed=true;dragged=false;downY=e.y();startOffset=position.offset;return true;}
    @Override public boolean mouseDragged(MouseButtonEvent e,double dx,double dy){if(headerDrag!=null)return headerDrag.mouseDragged(e,dx,dy);if(!pressed)return false;if(Math.abs(e.y()-downY)>4)dragged=true;if(dragged)position.offset=position.target=Math.clamp(startOffset+downY-e.y(),0,limit());return true;}
    @Override public boolean mouseReleased(MouseButtonEvent e){
        if(headerDrag!=null){headerDrag.mouseReleased(e);headerDrag=null;return true;}if(!pressed)return false;pressed=false;if(dragged||!isMouseOver(e.x(),e.y()))return true;
        int index=(int)((e.y()-getY()+position.offset-headerHeight())/rowHeight);if(index<0||index>=rows.size())return true;var row=rows.get(index);
        double localY=e.y()-getY()+position.offset-headerHeight()-index*rowHeight;
        if(localY<0)return true;
        if(row.action().isEmpty()){if(localY<rowHeight-8&&row.enabled())row.press().run();}
        else if(localY>=rowHeight-42&&localY<rowHeight-18){
            int bw=row.secondary().isEmpty()?80:(getWidth()-32)/2;
            if(e.x()>=getX()+getWidth()-12-bw&&e.x()<getX()+getWidth()-12&&row.enabled())row.press().run();
            else if(e.x()>=getX()+12&&e.x()<getX()+12+bw&&row.remove()!=null)row.remove().run();
        }return true;
    }
    @Override protected void updateWidgetNarration(NarrationElementOutput output){}
}
