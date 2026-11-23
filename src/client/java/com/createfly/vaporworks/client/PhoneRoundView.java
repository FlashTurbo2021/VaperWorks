package com.createfly.vaporworks.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** One reusable texture; circular alpha lives in the image, including its antialiased edge. */
final class PhoneRoundView {
    private static final Identifier ID=Identifier.fromNamespaceAndPath("vaporworks","phone_round");
    private static byte[] displayed;private static DynamicTexture texture;
    static void draw(GuiGraphicsExtractor g,int x,int y,int size){
        byte[] bytes=PhoneRoundClient.image;
        if(bytes!=null&&bytes!=displayed){try{var decoded=javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(bytes));if(decoded==null||decoded.getWidth()!=256||decoded.getHeight()!=256)throw new java.io.IOException("Invalid round frame");
            var image=new NativeImage(256,256,false);
            for(int yy=0;yy<256;yy++)for(int xx=0;xx<256;xx++){double distance=Math.hypot(xx-127.5,yy-127.5);int alpha=(int)(Math.clamp(128-distance,0,1)*255);image.setPixel(xx,yy,(decoded.getRGB(xx,yy)&0xffffff)|(alpha<<24));}
            if(texture==null){texture=new DynamicTexture(()->"Phone video circle",image);Minecraft.getInstance().getTextureManager().register(ID,texture);}else{texture.setPixels(image);texture.upload();}displayed=bytes;
        }catch(Exception e){PhoneRoundClient.failure="Не удалось показать кадр";}}
        if(texture!=null)g.blit(RenderPipelines.GUI_TEXTURED,ID,x,y,0,0,size,size,256,256,256,256,-1);
        else{PhoneButton.rounded(g,x,y,size,size,size/2,0xff263c55);PhoneIcons.draw(g,"video",x+size/2,y+size/2,40,0xffb4c9e9);}
    }
    static void clear(){if(texture!=null){Minecraft.getInstance().getTextureManager().release(ID);texture=null;}displayed=null;}
    private PhoneRoundView(){}
}
