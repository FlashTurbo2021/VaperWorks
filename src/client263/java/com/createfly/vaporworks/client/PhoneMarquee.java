package com.createfly.vaporworks.client;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
final class PhoneMarquee {
    static void draw(GuiGraphicsExtractor g,String text,int x,int y,int width,int color){
        var font=Minecraft.getInstance().font;var label=PhoneTheme.label(text);int length=font.width(label);
        if(length<=width){PhoneTypography.draw(g,font,label,x,y,color);return;}
        int gap=36,shift=(int)((System.nanoTime()/1_000_000_000d*24)%(length+gap));
        g.enableScissor(x,y-2,x+width,y+16);
        PhoneTypography.draw(g,font,label,x-shift,y,color);
        PhoneTypography.draw(g,font,label,x-shift+length+gap,y,color);g.disableScissor();
    }
}
