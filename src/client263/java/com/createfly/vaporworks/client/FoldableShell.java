package com.createfly.vaporworks.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

final class FoldableShell {
    private static final int GLASS = 0xff090d15;

    static void bezel(GuiGraphicsExtractor g, int x, int y, int w, int h, int radius, int trim, boolean hinge) {
        PhoneButton.rounded(g,x-5,y-5,w+10,h+10,radius+5,trim);
        PhoneButton.rounded(g,x-4,y-4,w+8,h+8,radius+4,GLASS);
        if(hinge){
            PhoneButton.rounded(g,x-7,y+radius,4,h-2*radius,2,trim);
            PhoneButton.rounded(g,x-6,y+radius+3,1,h-2*radius-6,1,0x60091120);
        }
    }

    static void back(GuiGraphicsExtractor g, int x, int y, int w, int h, int radius, int trim) {
        bezel(g,x,y,w,h,radius,trim,false);
        PhoneButton.rounded(g,x,y,w,h,radius,0xff161c2a);
    }

    static void cover(GuiGraphicsExtractor g, Font font, PhoneFold phone, int trim, String time, String call) {
        int w=phone.closedWidth,h=PhoneFold.DISPLAY_HEIGHT/2;
        int x=-w/2,y=-h/2;
        bezel(g,x,y,w,h,phone.radius,trim,false);
        PhoneButton.rounded(g,x+8,y+8,w-16,h-16,13,0xff19213b);
        PhoneTypography.centered(g,font,time,0,-16,31,w-56,0xffedf4ff);
        if(!call.isEmpty())PhoneTypography.centered(g,font,call,0,24,12,w-56,0xffccd9ff);
        PhoneButton.circle(g,w/2-41,h/2-36,17,GLASS);
        PhoneButton.circle(g,w/2-61,h/2-36,17,GLASS);
    }

    private FoldableShell() {}
}
