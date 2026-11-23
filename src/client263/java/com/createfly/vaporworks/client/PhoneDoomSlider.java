package com.createfly.vaporworks.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

/** Uses vanilla slider input and narration with the phone's colours. */
final class PhoneDoomSlider extends AbstractSliderButton {
    private final PhoneTheme theme;
    private final boolean sensitivity;
    private final java.util.function.IntConsumer changed;
    PhoneDoomSlider(int x,int y,int width,PhoneTheme theme,boolean sensitivity,java.util.function.IntConsumer changed){
        super(x,y,width,60,Component.empty(),sensitivity?(Math.clamp(theme.doomSensitivity,25,400)-25)/375d:Math.clamp(theme.doomVolume,0,100)/100d);
        this.theme=theme;this.sensitivity=sensitivity;this.changed=changed;updateMessage();
    }
    private int percent(){return sensitivity?25+(int)Math.round(value*375):(int)Math.round(value*100);}
    @Override protected void updateMessage(){setMessage(Component.literal((sensitivity?"Чувствительность · ":"Громкость · ")+percent()+"%"));}
    @Override protected void applyValue(){if(changed!=null)changed.accept(percent());}
    @Override public void extractWidgetRenderState(GuiGraphicsExtractor g,int mouseX,int mouseY,float partial){
        var font=Minecraft.getInstance().font;
        PhoneButton.rounded(g,getX(),getY(),getWidth(),getHeight(),16,theme.card());
        g.enableScissor(getX()+8,getY(),getX()+getWidth()-8,getY()+getHeight());
        PhoneTypography.left(g,font,getMessage().getString(),getX()+12,getY()+10,10,getWidth()-24,theme.text());
        int start=getX()+12,end=getX()+getWidth()-12,cy=getY()+43;
        PhoneButton.rounded(g,start,cy-2,end-start,4,2,theme.surface());
        int knob=start+(int)Math.round(value*(end-start));
        PhoneButton.rounded(g,start,cy-2,Math.max(1,knob-start),4,2,theme.accent());
        PhoneButton.rounded(g,knob-4,cy-7,8,14,4,isFocused()?theme.accentText():theme.accent());
        g.disableScissor();
    }
}
