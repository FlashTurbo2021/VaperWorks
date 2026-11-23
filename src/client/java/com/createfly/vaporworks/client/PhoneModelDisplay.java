package com.createfly.vaporworks.client;

import com.createfly.vaporworks.PhoneItem;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.Identifier;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Refresh the held phone's model display from the physical item's preferences. */
final class PhoneModelDisplay {
    private static String previous="";
    private static int ticks;
    static int updates;
    static void tick(Minecraft mc){
        if(mc.player==null){previous="";return;}
        var stack=mc.player.getMainHandItem();if(!(stack.getItem() instanceof PhoneItem))stack=mc.player.getOffhandItem();
        if(!(stack.getItem() instanceof PhoneItem)){previous="";return;}
        if(++ticks%10!=0)return;
        String device=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        var theme=PhoneTheme.load();theme.device=device;
        String time=LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
        int battery=Math.clamp(100*PhoneItem.charge(stack)/PhoneItem.CAPACITY,0,100);
        int signal=Math.clamp(PhoneClient.comms.state.signal(),0,4);
        String key=signal+device+com.createfly.vaporworks.PhoneData.JSON.toJson(theme)+time+battery;
        try{
            var texture=mc.getTextureManager().getTexture(TextureAtlas.LOCATION_ITEMS);
            if(!(texture instanceof TextureAtlas atlas))return;
            var sprite=atlas.getSprite(Identifier.fromNamespaceAndPath("vaporworks","item/"+device+"_display"));
            if(!sprite.contents().name().getPath().equals("item/"+device+"_display"))return;
            key+=System.identityHashCode(sprite);if(key.equals(previous))return;
            NativeImage image=draw(mc,theme,time,battery,signal,sprite.contents().width(),sprite.contents().height());
            var gpu=atlas.getTexture();
            for(int mip=0;mip<gpu.getMipLevels();mip++){
                int w=Math.max(1,image.getWidth()>>mip),h=Math.max(1,image.getHeight()>>mip);
                try(var scaled=new NativeImage(w,h,false)){
                    image.resizeSubRectTo(0,0,image.getWidth(),image.getHeight(),scaled);
                    RenderSystem.getDevice().createCommandEncoder().writeToTexture(gpu,scaled,mip,0,sprite.getX()>>mip,sprite.getY()>>mip);
                }
            }
            image.close();previous=key;updates++;
        }catch(Exception | LinkageError e){if(!key.equals(previous)){System.err.println("Phone model display: "+e.getMessage());previous=key;}}
    }
    private static NativeImage resource(Minecraft mc,String path)throws Exception{try(var in=mc.getResourceManager().open(Identifier.fromNamespaceAndPath("vaporworks",path))){return NativeImage.read(in);}}
    private static NativeImage draw(Minecraft mc,PhoneTheme t,String time,int battery,int signal,int w,int h)throws Exception{
        var c=new Canvas();
        // Keep the existing model's wallpaper, widgets and icon layout intact.
        // Only the cellular indicator is overlaid on the original display art.
        try(var original=resource(mc,"textures/item/"+t.device+"_display.png")){
            c.blit(original,0,0,236,440);
        }
        for(int bar=0;bar<4;bar++){
            int height=4+bar*2;
            c.round(160+bar*5,23-height,3,height,.5,bar<signal?0xffffffff:0xff68788e);
        }
        if(w==944&&h==1760)return c.image;
        var result=new NativeImage(w,h,false);c.image.resizeSubRectTo(0,0,944,1760,result);c.image.close();return result;
    }
    private static final class Canvas {
        final NativeImage image=new NativeImage(944,1760,true);
        void blend(int x,int y,int pixel){if(x<0||y<0||x>=944||y>=1760)return;int a=pixel>>>24;if(a==0)return;int old=image.getPixel(x,y);int r=(((pixel>>16)&255)*a+((old>>16)&255)*(255-a))/255,g=(((pixel>>8)&255)*a+((old>>8)&255)*(255-a))/255,b=((pixel&255)*a+(old&255)*(255-a))/255;image.setPixel(x,y,0xff000000|r<<16|g<<8|b);}
        void blit(NativeImage source,double x,double y,double w,double h){int sw=Math.max(1,(int)Math.round(w*4)),sh=Math.max(1,(int)Math.round(h*4));try(var resized=new NativeImage(sw,sh,false)){source.resizeSubRectTo(0,0,source.getWidth(),source.getHeight(),resized);for(int j=0;j<sh;j++)for(int i=0;i<sw;i++)blend((int)Math.round(x*4)+i,(int)Math.round(y*4)+j,resized.getPixel(i,j));}}
        void text(String value,double x,double y,int size,boolean center,int color)throws Exception{try(var text=PhoneTypography.rasterImage(value,4)){double w=text.getWidth()/4.0*size/10.0,h=13.0*size/10.0;for(int j=0;j<text.getHeight();j++)for(int i=0;i<text.getWidth();i++)text.setPixel(i,j,(text.getPixel(i,j)&0xff000000)|(color&0xffffff));blit(text,center?x-w/2:x,y,w,h);}}
        void round(double x,double y,double w,double h,double r,int color){for(int j=(int)(y*4);j<(y+h)*4;j++)for(int i=(int)(x*4);i<(x+w)*4;i++){double dx=Math.max(Math.abs((i+.5)/4-(x+w/2))-(w/2-r),0),dy=Math.max(Math.abs((j+.5)/4-(y+h/2))-(h/2-r),0);double coverage=Math.clamp((r-Math.hypot(dx,dy))*4+.5,0,1);blend(i,j,((int)(255*coverage)<<24)|(color&0xffffff));}}
    }
    private PhoneModelDisplay(){}
}
