package com.createfly.vaporworks.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

import java.awt.image.BufferedImage;
import java.util.UUID;

final class PhoneCameraPreview implements AutoCloseable {
    private final Identifier id=Identifier.fromNamespaceAndPath("vaporworks","camera_preview/"+UUID.randomUUID());
    private PhoneSmoothTexture texture;
    private boolean isCircular;

    boolean draw(GuiGraphicsExtractor g,PhoneWebcam webcam,int x,int y,int diameter,boolean circular) {
        if(webcam==null)return false;
        BufferedImage frame=webcam.takePreview();
        if(frame!=null){
            int size=frame.getWidth();
            NativeImage image=texture==null?null:texture.getPixels();
            boolean create=image==null||image.getWidth()!=size||isCircular!=circular;
            if(create){
                close();
                image=new NativeImage(size,size,true);
                isCircular=circular;
            }
            int[] pixels=frame.getRGB(0,0,size,size,null,0,size);
            double radius=size/2.0;
            for(int row=0;row<size;row++){
                for(int col=0;col<size;col++){
                    int pixel=pixels[row*size+size-1-col];
                    if(circular){
                        double pixelRadius=Math.hypot(col+.5-radius,row+.5-radius);
                        int alpha=(int)(255*Math.clamp(radius-pixelRadius,0,1));
                        pixel=(pixel&0xffffff)|(alpha<<24);
                    }
                    image.setPixel(col,row,pixel);
                }
            }
            if(create){
                texture=new PhoneSmoothTexture("Local camera preview",image);
                Minecraft.getInstance().getTextureManager().register(id,texture);
            }else texture.upload();
        }
        if(texture==null)return false;
        int edge=texture.getPixels().getWidth();
        g.blit(RenderPipelines.GUI_TEXTURED,id,x,y,0,0,diameter,diameter,edge,edge,edge,edge);
        return true;
    }

    @Override public void close() {
        if(texture!=null)Minecraft.getInstance().getTextureManager().release(id);
        texture=null;
    }
}
