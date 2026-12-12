package com.createfly.vaporworks.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** Smooth glyph textures exported from the editable SVG sources under model_sources/phone. */
final class PhoneIcons {
    private static final java.util.Map<String,Identifier> GLYPHS=new java.util.HashMap<>();
    private static Identifier texture(String icon){
        if (switch (icon) {
            case "call", "hangup", "mic", "mic_off", "speaker", "speaker_off" -> true;
            default -> false;
        }) return Identifier.fromNamespaceAndPath("vaporworks", "textures/gui/phone/" + icon + ".png");
        return GLYPHS.computeIfAbsent(icon,key->{
            var source=Identifier.fromNamespaceAndPath("vaporworks","textures/gui/phone/"+key+".png");
            var client=net.minecraft.client.Minecraft.getInstance();
            try(var in=client.getResourceManager().open(source)){
                var id=Identifier.fromNamespaceAndPath("vaporworks","phone_glyph/"+key);
                client.getTextureManager().register(id,new PhoneSmoothTexture("Phone glyph "+key,com.mojang.blaze3d.platform.NativeImage.read(in)));
                return id;
            }catch(java.io.IOException error){return source;}
        });
    }
    static void draw(GuiGraphicsExtractor g,String icon,int x,int y,int color){
        draw(g,icon,x,y,32,color);
    }
    static void draw(GuiGraphicsExtractor g,String icon,int x,int y,int size,int color){
        g.blit(RenderPipelines.GUI_TEXTURED,texture(icon),x-size/2,y-size/2,0,0,size,size,256,256,256,256,icon.equals("max")?0xffffffff:color);
    }
    private static final Identifier BATTERY=Identifier.fromNamespaceAndPath("vaporworks","phone_battery_smooth");
    private static int batteryPercent=-1,batteryColor;
    private static PhoneSmoothTexture batteryTexture;
    private static double capsuleDistance(double x,double y,double cx,double cy,double halfWidth,double halfHeight,double radius){
        double dx=Math.abs(x-cx)-(halfWidth-radius),dy=Math.abs(y-cy)-(halfHeight-radius);
        return Math.hypot(Math.max(dx,0),Math.max(dy,0))+Math.min(Math.max(dx,dy),0)-radius;
    }
    static void battery(GuiGraphicsExtractor g,int x,int y,int percent,int color){
        percent=Math.clamp(percent,0,100);
        if(batteryTexture==null||batteryPercent!=percent||batteryColor!=color){
            int factor=16;var image=new com.mojang.blaze3d.platform.NativeImage(32*factor,14*factor,true);
            for(int py=0;py<14*factor;py++)for(int px=0;px<32*factor;px++){
                double xx=(px+.5)/factor,yy=(py+.5)/factor;
                double body=capsuleDistance(xx,yy,14.75,6.75,14.5,6.5,6.5);
                double terminal=capsuleDistance(xx,yy,29.5,6.75,1.75,2.5,1.75);
                int alpha=(int)(Math.clamp(.5-body*factor,0,1)*255);
                int tint=xx<=Math.max(3,29*percent/100.0)?(percent<=15?0xffff7487:color):0xff566279;
                image.setPixel(px,py,alpha<<24|(tint&0xffffff));
            }
            if(batteryTexture==null){batteryTexture=new PhoneSmoothTexture("Smooth battery",image);net.minecraft.client.Minecraft.getInstance().getTextureManager().register(BATTERY,batteryTexture);}
            else{batteryTexture.setPixels(image);batteryTexture.upload();}
            batteryPercent=percent;batteryColor=color;
        }
        g.blit(RenderPipelines.GUI_TEXTURED,BATTERY,x,y,0,0,32,14,512,224,512,224,-1);
        var font=net.minecraft.client.Minecraft.getInstance().font;var label=PhoneTheme.label(""+percent);
        g.pose().pushMatrix();g.pose().translate(x+14.5f,y+2);g.pose().scale(.75f,.75f);
        int ink=percent>55&&(((color>>16)&255)*299+((color>>8)&255)*587+(color&255)*114)>150000?0xff17233a:0xffffffff;
        g.pose().translate(-.15f,0);PhoneTypography.draw(g,font,label,-font.width(label)/2,0,ink);g.pose().translate(.3f,0);PhoneTypography.draw(g,font,label,-font.width(label)/2,0,ink);g.pose().popMatrix();
    }
    private PhoneIcons(){}
}
