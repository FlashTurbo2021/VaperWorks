package com.createfly.vaporworks.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Font;
import java.util.UUID;

final class PhonePictureView {
    static void draw(GuiGraphicsExtractor g,Font font,String id,int x,int y,int w,int h){
        if(!FabricLoader.getInstance().isModLoaded("camerapture"))return;
        try{drawLoaded(g,font,UUID.fromString(id),x,y,w,h);}catch(IllegalArgumentException ignored){}
    }
    private static void drawLoaded(GuiGraphicsExtractor g,Font font,UUID id,int x,int y,int w,int h){
        var image=me.chrr.camerapture.picture.ClientPictureStore.getInstance().getServerPicture(id);
        me.chrr.camerapture.util.PictureDrawingUtil.drawPicture(g,font,image,x,y,w,h);
    }
    private PhonePictureView(){}
}
