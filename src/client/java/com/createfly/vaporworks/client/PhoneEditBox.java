package com.createfly.vaporworks.client;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import com.createfly.vaporworks.client.mixin.PhoneEditBoxAccessor;
/** Keeps vanilla editing, selection, clipboard and scrolling; draws with the phone typeface. */
final class PhoneEditBox extends EditBox {
    private final Font phoneFont;private final int color,muted;
    private net.minecraft.network.chat.Component hint=PhoneTheme.label("Сообщение…");
    @Override public void setHint(net.minecraft.network.chat.Component value){super.setHint(value);hint=value;}
    PhoneEditBox(Font font,int x,int y,int width,int height,int color,int muted){
        super(font,x,y,width,height,PhoneTheme.label("Сообщение"));phoneFont=font;this.color=color;this.muted=muted;
        setBordered(false);setMaxLength(256);setTextColor(color);setTextShadow(false);
    }
    @Override public void extractWidgetRenderState(GuiGraphicsExtractor g,int mx,int my,float tick){
        if(!isVisible())return;
        var access=(PhoneEditBoxAccessor)(Object)this;String value=getValue();int start=Math.clamp(access.vaporworks$displayPos(),0,value.length());
        String visible=phoneFont.plainSubstrByWidth(value.substring(start),getWidth());
        int cursor=getCursorPosition(),selection=access.vaporworks$highlightPos();
        int a=Math.clamp(Math.min(cursor,selection)-start,0,visible.length()),b=Math.clamp(Math.max(cursor,selection)-start,0,visible.length());
        g.enableScissor(getX(),getY()-2,getX()+getWidth(),getY()+getHeight());
        if(a!=b)g.fill(getX()+phoneFont.width(visible.substring(0,a)),getY()+2,getX()+phoneFont.width(visible.substring(0,b)),getY()+15,(PhoneButton.accentColor&0xffffff)|0x66000000);
        PhoneTypography.draw(g,phoneFont,value.isEmpty()?hint:PhoneTheme.label(visible),getX(),getY(),value.isEmpty()?muted:color);
        if(isFocused()&&(System.currentTimeMillis()/500)%2==0&&cursor>=start&&cursor<=start+visible.length()){
            int xx=getX()+phoneFont.width(visible.substring(0,cursor-start));g.fill(xx,getY()+2,xx+1,getY()+15,PhoneButton.accentTextColor);
        }
        g.disableScissor();
    }
}
