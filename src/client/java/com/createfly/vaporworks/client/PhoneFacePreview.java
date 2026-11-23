package com.createfly.vaporworks.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** A live local preview only: no audio, recording, network traffic or identity recognition. */
final class PhoneFacePreview {
    private static final Identifier ID=Identifier.fromNamespaceAndPath("vaporworks","face_preview");
    private PhoneRoundCamera camera;
    private volatile NativeImage pending;
    private PhoneSmoothTexture texture;
    private volatile long lastFrame;
    private volatile boolean open;
    volatile boolean hasFrame;
    volatile String error="";
    boolean start(){
        close();hasFrame=false;error="";
        if(!FabricLoader.getInstance().isModLoaded("webcam")){error="Для предпросмотра нужен мод Webcam";return false;}
        open=true;
        try{camera=new PhoneRoundCamera(this::frame,()->{error="Камера недоступна";});return true;}
        catch(Throwable e){close();error="Не удалось открыть веб-камеру";return false;}
    }
    private synchronized void frame(int width,int height,byte[] rgba){
        long now=System.nanoTime();if(!open||now-lastFrame<66_000_000L||width<1||height<1||rgba.length!=(long)width*height*4)return;
        lastFrame=now;int side=Math.min(width,height),ox=(width-side)/2,oy=(height-side)/2;
        var image=new NativeImage(384,384,false);
        for(int y=0;y<384;y++)for(int x=0;x<384;x++){
            int i=((oy+y*side/384)*width+ox+(383-x)*side/384)*4;
            double edge=192-Math.hypot(x-191.5,y-191.5);int alpha=(int)(Math.clamp(edge,0,1)*255);
            image.setPixel(x,y,alpha<<24|(rgba[i]&255)<<16|(rgba[i+1]&255)<<8|(rgba[i+2]&255));
        }
        if(pending!=null)pending.close();pending=image;hasFrame=true;
    }
    synchronized void draw(GuiGraphicsExtractor g,int x,int y,int size){
        if(pending!=null){if(texture==null){texture=new PhoneSmoothTexture("Local face preview",pending);Minecraft.getInstance().getTextureManager().register(ID,texture);}else{texture.setPixels(pending);texture.upload();}pending=null;}
        if(texture!=null)g.blit(RenderPipelines.GUI_TEXTURED,ID,x,y,0,0,size,size,384,384,384,384,-1);
        else{PhoneButton.rounded(g,x,y,size,size,size/2,0xff213757);PhoneIcons.draw(g,"face",x+size/2,y+size/2,52,0xffa9c4f6);}
    }
    synchronized void close(){open=false;if(camera!=null){camera.close();camera=null;}if(pending!=null){pending.close();pending=null;}if(texture!=null){Minecraft.getInstance().getTextureManager().release(ID);texture=null;}}
}
