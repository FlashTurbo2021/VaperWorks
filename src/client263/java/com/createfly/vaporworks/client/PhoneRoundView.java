package com.createfly.vaporworks.client;

import com.createfly.vaporworks.clientonly.RoundMessages;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.UUID;

final class PhoneRoundView implements AutoCloseable {
    private Identifier texture;
    private int edge;

    boolean ready(){return texture!=null;}

    void load(byte[] bytes){
        close();
        try(var input=ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))){
            var readers=ImageIO.getImageReaders(input);
            if(!readers.hasNext())return;
            var reader=readers.next();
            try{
                reader.setInput(input);
                int size=reader.getWidth(0);
                if(!reader.getFormatName().equalsIgnoreCase("jpeg")||!RoundMessages.validSize(size,reader.getHeight(0)))return;
                var atlas=reader.read(0);
                edge=size/RoundMessages.GRID;
                var image=new NativeImage(size,size,true);
                double radius=edge/2.0;
                for(int y=0;y<size;y++){
                    for(int x=0;x<size;x++){
                        double distance=Math.hypot(x%edge+.5-radius,y%edge+.5-radius);
                        int alpha=(int)Math.round(255*Math.clamp(radius-distance-0.5,0,1));
                        image.setPixel(x,y,alpha<<24|atlas.getRGB(x,y)&0xffffff);
                    }
                }
                texture=Identifier.fromNamespaceAndPath("vaporworks","phone_round/"+UUID.randomUUID());
                Minecraft.getInstance().getTextureManager().register(texture,new PhoneSmoothTexture("MAX video message",image));
            }finally{reader.dispose();}
        }catch(IOException ignored){}
    }

    void draw(GuiGraphicsExtractor g,int x,int y,int diameter,long elapsed){
        if(texture==null)return;
        int frame=(int)Math.clamp(elapsed/RoundMessages.INTERVAL_MS,0,RoundMessages.COUNT-1);
        int total=edge*RoundMessages.GRID;
        g.blit(RenderPipelines.GUI_TEXTURED,texture,x,y,frame%RoundMessages.GRID*edge,
                frame/RoundMessages.GRID*edge,diameter,diameter,edge,edge,total,total,-1);
    }

    @Override public void close(){
        if(texture==null)return;
        Minecraft.getInstance().getTextureManager().release(texture);
        texture=null;
    }
}
