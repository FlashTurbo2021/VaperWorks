package com.createfly.vaporworks.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

/** Uses vanilla slider input and narration with the phone's colours. */
final class PhoneEffectSlider extends AbstractSliderButton {
    private final PhoneTheme theme;
    private final boolean vaporfx;
    PhoneEffectSlider(int x,int y,int width,PhoneTheme theme){
        this(x,y,width,theme,false);
    }
    PhoneEffectSlider(int x,int y,int width,PhoneTheme theme,boolean vaporfx){
        super(x,y,width,60,Component.empty(),vaporfx?com.createfly.vaporworks.clientonly.VisualEffectSettings.intensity():Minecraft.getInstance().options.screenEffectScale().get());
        this.theme=theme;this.vaporfx=vaporfx;updateMessage();
    }
    void intensity(double intensity){setValue(intensity);}
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
        if(!visible||!active||!isMouseOver(x,y)||vertical==0)return false;
        setValue(value+vertical*.05);return true;
    }
    @Override protected void updateMessage(){setMessage(Component.literal((vaporfx?"Эффекты VaperWorks · ":"Экранные эффекты · ")+Math.round(value*100)+"%"));}
    @Override protected void applyValue(){
        if(vaporfx){com.createfly.vaporworks.clientonly.VisualEffectSettings.set(value);return;}
        var mc=Minecraft.getInstance();mc.options.screenEffectScale().set(Math.round(value*100)/100d);mc.options.save();
    }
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
