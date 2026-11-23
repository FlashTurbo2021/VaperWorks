package com.createfly.vaporworks.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

/** Uses vanilla slider input and narration with the phone's colours. */
final class PhoneMusicSlider extends AbstractSliderButton {
    private final PhoneTheme theme;
    private final boolean sensitivity;
    
    PhoneMusicSlider(int x,int y,int width,PhoneTheme theme,boolean sensitivity){
        super(x,y,width,60,Component.empty(),sensitivity?com.createfly.vaporworks.clientonly.BoomboxAudio.volume:com.createfly.vaporworks.clientonly.BoomboxAudio.progress());
        this.theme=theme;this.sensitivity=sensitivity;updateMessage();
    }
    @Override protected void updateMessage(){setMessage(Component.literal(sensitivity?"Громкость · "+Math.round(value*100)+"%":com.createfly.vaporworks.clientonly.BoomboxAudio.time()+" / "+com.createfly.vaporworks.clientonly.BoomboxAudio.duration()));}
    @Override protected void applyValue(){if(sensitivity)com.createfly.vaporworks.clientonly.BoomboxAudio.volume((float)value);else com.createfly.vaporworks.clientonly.BoomboxAudio.seekFraction(value);}
    @Override public void extractWidgetRenderState(GuiGraphicsExtractor g,int mouseX,int mouseY,float partial){
        if(!sensitivity)value=com.createfly.vaporworks.clientonly.BoomboxAudio.progress();updateMessage();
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
