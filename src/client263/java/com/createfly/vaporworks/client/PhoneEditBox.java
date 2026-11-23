package com.createfly.vaporworks.client;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import com.createfly.vaporworks.clientonly.mixin.PhoneEditBoxAccessor;
/** Keeps vanilla editing and clipboard, using phone font metrics for drawing, scrolling and pointer selection. */
final class PhoneEditBox extends EditBox {
    private int visibleStart;
    private final Font phoneFont;private final int color,muted;
    private net.minecraft.network.chat.Component hint=PhoneTheme.label("Сообщение…");
    @Override public void setHint(net.minecraft.network.chat.Component value){super.setHint(value);hint=value;}
    PhoneEditBox(Font font,int x,int y,int width,int height,int color,int muted){
        super(font,x,y,width,height,PhoneTheme.label("Сообщение"));phoneFont=font;this.color=color;this.muted=muted;
        setBordered(false);setMaxLength(256);setTextColor(color);setTextShadow(false);
    }
    private int width(String text){return phoneFont.width(PhoneTheme.label(text));}
    private void scrollToCursor(){
        String text=getValue();int cursor=getCursorPosition();visibleStart=Math.min(visibleStart,cursor);
        while(visibleStart<cursor&&width(text.substring(visibleStart,cursor))>getWidth()-2)
            visibleStart=text.offsetByCodePoints(visibleStart,1);
    }
    private int positionAt(double mouseX){
        scrollToCursor();String text=getValue();double x=mouseX-getX();int previous=visibleStart;
        for(int end=visibleStart;end<text.length();){
            end=text.offsetByCodePoints(end,1);
            if(x<(width(text.substring(visibleStart,previous))+width(text.substring(visibleStart,end)))/2.0)return previous;
            previous=end;
        }
        return text.length();
    }
    @Override public void onClick(net.minecraft.client.input.MouseButtonEvent event,boolean doubleClick){
        moveCursorTo(positionAt(event.x()),(event.modifiers()&1)!=0);
    }
    @Override protected void onDrag(net.minecraft.client.input.MouseButtonEvent event,double dx,double dy){
        moveCursorTo(positionAt(event.x()),true);
    }
    @Override public void extractWidgetRenderState(GuiGraphicsExtractor g,int mx,int my,float tick){
        if(!isVisible())return;
        var access=(PhoneEditBoxAccessor)(Object)this;String value=getValue();scrollToCursor();int start=visibleStart;
        int end=start;while(end<value.length()){int next=value.offsetByCodePoints(end,1);if(width(value.substring(start,next))>getWidth())break;end=next;}
        String visible=value.substring(start,end);
        int cursor=getCursorPosition(),selection=access.vaporworks$highlightPos();
        int a=Math.clamp(Math.min(cursor,selection)-start,0,visible.length()),b=Math.clamp(Math.max(cursor,selection)-start,0,visible.length());
        g.enableScissor(getX(),getY()-2,getX()+getWidth(),getY()+getHeight());
        if(a!=b)g.fill(getX()+width(visible.substring(0,a)),getY()+2,getX()+width(visible.substring(0,b)),getY()+15,(PhoneButton.accentColor&0xffffff)|0x66000000);
        PhoneTypography.draw(g,phoneFont,value.isEmpty()?hint:PhoneTheme.label(visible),getX(),getY(),value.isEmpty()?muted:color);
        if(isFocused()&&(System.currentTimeMillis()/500)%2==0&&cursor>=start&&cursor<=start+visible.length()){
            int xx=getX()+width(visible.substring(0,cursor-start));g.fill(xx,getY()+2,xx+1,getY()+15,PhoneButton.accentTextColor);
        }
        g.disableScissor();
    }
}
