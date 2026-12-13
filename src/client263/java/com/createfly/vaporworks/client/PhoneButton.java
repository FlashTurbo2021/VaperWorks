package com.createfly.vaporworks.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;

/** Custom One UI controls, with no vanilla button sprites. */
final class PhoneButton extends AbstractButton {
    static String device="samsung";
    static boolean monochromeIcons;
    private static boolean usesRoundedHandset(String d){return d.startsWith("handset_004")||d.equals("handset_001");}
    static int iconContainerColor=0xff243d35,iconInkColor=0xffc5dbcb;
    static int accentColor=0xff3172ed,accentTextColor=0xffa9c8ff,onAccentColor=0xffffffff,surfaceColor=0xff363639;
    private static int accent(){return accentColor;}
    private final Runnable action;
    private String icon;private int iconColor;
    private Integer buttonFill,buttonText;
    PhoneButton secondary(int fill,int text){buttonFill=fill;buttonText=text;return this;}
    private boolean hitOnly,rotation;
    private String toolbarIcon;
    PhoneButton toolbar(String name){toolbarIcon=name;return this;}
    PhoneButton rotation(){rotation=true;return this;}
    PhoneButton hitOnly(){hitOnly=true;return this;}
    private boolean transparent,closeIcon,backIcon,keypad,backspace;
    PhoneButton backspace(){backspace=true;transparent=true;return this;}
    private Boolean toggle;
    PhoneButton toggle(boolean enabled){toggle=enabled;return this;}
    private boolean row;private int rowText,rowMuted;private int keyColor=0xffffffff;
    PhoneButton row(int text,int muted){row=true;transparent=true;rowText=text;rowMuted=muted;return this;}
    PhoneButton backIcon(){backIcon=true;transparent=true;return this;}
    PhoneButton keypad(){keypad=true;return this;}
    PhoneButton keypad(int color){keypad=true;keyColor=color;return this;}
    PhoneButton closeIcon(){closeIcon=true;transparent=true;return this;}
    private String glyph;private int glyphColor;
    PhoneButton glyph(String name,int color){glyph=name;glyphColor=color;return this;}
    PhoneButton(String label,int x,int y,int width,int height,Runnable action){super(x,y,width,height,PhoneTheme.label(label));this.action=action;}
    PhoneButton icon(String name,int color){icon=name;iconColor=color;return this;}
    PhoneButton transparent(){transparent=true;return this;}
    @Override protected boolean isValidClickButton(net.minecraft.client.input.MouseButtonInfo input){return input.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT;}
    @Override public void playDownSound(net.minecraft.client.sounds.SoundManager soundManager){}
    @Override public void onPress(InputWithModifiers input){action.run();}
    private static final net.minecraft.resources.Identifier SURFACE=net.minecraft.resources.Identifier.fromNamespaceAndPath("vaporworks","textures/gui/phone/surface.png");
    static void focusRing(GuiGraphicsExtractor g,int x,int y,int w,int h,int color){
        g.nextStratum();
        g.fill(x,y,x+w,y+1,color);
        g.fill(x,y+h-1,x+w,y+h,color);
        g.fill(x,y+1,x+1,y+h-1,color);
        g.fill(x+w-1,y+1,x+w,y+h-1,color);
    }

    static void rounded(GuiGraphicsExtractor g,int x,int y,int w,int h,int color){rounded(g,x,y,w,h,12,color);}
    private static final java.util.Map<String,net.minecraft.resources.Identifier> SHAPES=new java.util.HashMap<>();
    static void rounded(GuiGraphicsExtractor g,int x,int y,int w,int h,int radius,int color){
        if(w<=0||h<=0)return;
        int r=Math.clamp(radius,0,Math.min(w,h)/2);
        if(Minecraft.getInstance().gui.screen() instanceof PhoneScreen screen&&screen.isLaptop())r=Math.min(r,6);
        String key=w+"_"+h+"_"+r;
        var id=SHAPES.get(key);
        if(id==null&&SHAPES.size()<512){
            int factor=4,sw=w*factor,sh=h*factor;
            var image=new com.mojang.blaze3d.platform.NativeImage(sw,sh,true);
            for(int py=0;py<sh;py++)for(int px=0;px<sw;px++){
                double dx=Math.abs((px+.5)/factor-w/2.0)-(w/2.0-r);
                double dy=Math.abs((py+.5)/factor-h/2.0)-(h/2.0-r);
                double distance=Math.hypot(Math.max(dx,0),Math.max(dy,0))+Math.min(Math.max(dx,dy),0)-r;
                int alpha=(int)Math.round(255*Math.clamp(.5-distance*factor,0,1));
                image.setPixel(px,py,alpha<<24|0xffffff);
            }
            id=net.minecraft.resources.Identifier.fromNamespaceAndPath("vaporworks","phone_shape/"+key);
            Minecraft.getInstance().getTextureManager().register(id,new PhoneSmoothTexture("Phone rounded surface",image));SHAPES.put(key,id);
        }
        if(id!=null){g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,id,x,y,0,0,w,h,w*4,h*4,w*4,h*4,color);return;}
        roundedFallback(g,x,y,w,h,r,color);
    }
    private static void roundedFallback(GuiGraphicsExtractor g,int x,int y,int w,int h,int radius,int color){
        if(w<=0||h<=0)return;
        int r=Math.min(radius,Math.min(w,h)/2);
        int[] dx={0,r,w-r,w},dy={0,r,h-r,h},uv={0,192,576,768};
        for(int j=0;j<3;j++)for(int i=0;i<3;i++){
            int dw=dx[i+1]-dx[i],dh=dy[j+1]-dy[j];if(dw<=0||dh<=0)continue;
            g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,SURFACE,x+dx[i],y+dy[j],uv[i],uv[j],dw,dh,uv[i+1]-uv[i],uv[j+1]-uv[j],768,768,color);
        }
    }
    private static final net.minecraft.resources.Identifier CIRCLE=net.minecraft.resources.Identifier.fromNamespaceAndPath("vaporworks","phone_circle_smooth");
    private static boolean circleReady;
    static void circle(GuiGraphicsExtractor g,int x,int y,int size,int color){
        if(!circleReady){var image=new com.mojang.blaze3d.platform.NativeImage(256,256,true);
            for(int py=0;py<256;py++)for(int px=0;px<256;px++){
                int alpha=(int)(Math.clamp(127.5-Math.hypot(px-127.5,py-127.5),0,1)*255);
                image.setPixel(px,py,alpha<<24|0xffffff);
            }
            Minecraft.getInstance().getTextureManager().register(CIRCLE,new PhoneSmoothTexture("Smooth circular controls",image));circleReady=true;
        }
        g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,CIRCLE,x,y,0,0,size,size,256,256,256,256,color);
    }
    @Override protected void extractContents(GuiGraphicsExtractor g,int mx,int my,float tick){
        if(hitOnly)return;
        var font=Minecraft.getInstance().font;
        if(toolbarIcon!=null){
            int side=Math.min(getWidth(),getHeight());
            if(isHoveredOrFocused())circle(g,getX()+(getWidth()-side)/2,getY()+(getHeight()-side)/2,side,0x18ffffff);
            PhoneIcons.draw(g,toolbarIcon,getX()+getWidth()/2,getY()+getHeight()/2,15,accentTextColor);
        }else if(rotation){PhoneIcons.draw(g,"rotate",getX()+getWidth()/2,getY()+getHeight()/2,12,accentTextColor);
        }else if(backspace){PhoneIcons.draw(g,"backspace",getX()+getWidth()/2,getY()+getHeight()/2,20,accentTextColor);
        }else if(row){
            if(isHoveredOrFocused())rounded(g,getX(),getY(),getWidth(),getHeight(),12,(accent()&0xffffff)|0x18000000);
            float scale=Math.min(1f,(getWidth()-40f)/font.width(getMessage()));g.pose().pushMatrix();g.pose().translate(getX()+13,getY()+(getHeight()-14)/2f);g.pose().scale(scale,scale);
            PhoneTypography.draw(g,font,getMessage(),0,0,rowText);g.pose().popMatrix();
            if(toggle!=null){int tx=getX()+getWidth()-43,ty=getY()+(getHeight()-18)/2;
                rounded(g,tx,ty,32,18,9,toggle?accent():surfaceColor);
                rounded(g,tx+(toggle?16:2),ty+2,14,14,7,0xffffffff);
            }else PhoneIcons.draw(g,"chevron_right",getX()+getWidth()-15,getY()+getHeight()/2,12,rowMuted);
        }else if(backIcon){PhoneIcons.draw(g,"chevron",getX()+getWidth()/2,getY()+getHeight()/2,17,accentTextColor);
        }else if(keypad){
            rounded(g,getX(),getY(),getWidth(),getHeight(),getHeight()/2,keyColor==0xffffffff?(isHoveredOrFocused()?0x45ffffff:0x18ffffff):(isHoveredOrFocused()?0x22000000:0x09000000));
            g.pose().pushMatrix();g.pose().translate(getX()+getWidth()/2f,getY()+(getHeight()-18)/2f);g.pose().scale(1.8f,1.8f);
            PhoneTypography.draw(g,font,getMessage(),-font.width(getMessage())/2,0,keyColor);g.pose().popMatrix();
        }else if(closeIcon){
            if(isHoveredOrFocused())rounded(g,getX(),getY(),getWidth(),getHeight(),(accent()&0xffffff)|0x22000000);
            int cx=getX()+getWidth()/2,cy=getY()+getHeight()/2;
            PhoneIcons.draw(g,"close",cx,cy,21,accentTextColor);
        }else if(glyph!=null){
            int side=Math.min(getWidth(),getHeight());
            circle(g,getX()+(getWidth()-side)/2,getY()+(getHeight()-side)/2,side,active?glyphColor:0xff343b4b);
            PhoneIcons.draw(g,glyph,getX()+getWidth()/2,getY()+getHeight()/2,Math.min(26,side-12),active?(glyphColor==accent()?onAccentColor:0xffffffff):0xff8993a7);
            if(isHoveredOrFocused())circle(g,getX()+(getWidth()-side)/2,getY()+(getHeight()-side)/2,side,0x22ffffff);
        }else if(icon!=null){
            drawApp(g,font,getMessage().getString(),icon,active?iconColor:0xff777b87,getX(),getY(),getWidth(),getHeight(),isHoveredOrFocused());
        }else{
            if(!transparent)rounded(g,getX(),getY(),getWidth(),getHeight(),Math.min(getHeight()/2,PhoneStyle.radius(device)),!active?surfaceColor:buttonFill!=null?buttonFill:accent());
            else if(isHoveredOrFocused())rounded(g,getX(),getY(),getWidth(),getHeight(),(accent()&0xffffff)|0x22000000);
            PhoneTypography.draw(g,font,getMessage(),getX()+(getWidth()-font.width(getMessage()))/2,getY()+(getHeight()-13)/2,!active?0xff8993a7:buttonText!=null?buttonText:transparent?accentTextColor:onAccentColor);
        }
        // Focus uses the same rounded highlight as hover; no square vanilla outline.
    }
    static void drawApp(GuiGraphicsExtractor g,net.minecraft.client.gui.Font font,String title,String icon,int color,int x,int y,int width,int height,boolean hover){
        int s=Math.min(PhoneStyle.pixel(device)?32:40,height-16),cx=x+(width-s)/2;
        appTile(g,icon,color,cx,y,s,hover);
        if(PhoneStyle.pixel(device))return;
        var label=PhoneTheme.label(title);float scale=Math.min(.88f,(width-3f)/font.width(label));
        g.pose().pushMatrix();g.pose().translate(x+width/2f,y+s+5);g.pose().scale(scale,scale);
        PhoneTypography.draw(g,font,label,-font.width(label)/2,0,0xffffffff);g.pose().popMatrix();
    }
    static void appTile(GuiGraphicsExtractor g,String icon,int color,int x,int y,int size,boolean hover){
        PhoneAppIcons.draw(g,device,icon,color,x,y,size,hover);
    }
    @Override protected void updateWidgetNarration(NarrationElementOutput output){defaultButtonNarrationText(output);}
}
