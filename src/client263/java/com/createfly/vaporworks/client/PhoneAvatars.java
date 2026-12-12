package com.createfly.vaporworks.client;

import com.createfly.vaporworks.clientonly.RelayClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import java.util.*;

/** Read the skin supplied by the running client, including server/offline skin mods. */
final class PhoneAvatars {
    private static final Map<String,Identifier> cached=new HashMap<>();
    private static String room="";
    static boolean draw(GuiGraphicsExtractor graphics,String account,int cx,int cy,int size){
        var mc=Minecraft.getInstance();if(mc.getConnection()==null)return false;
        String scope=mc.getCurrentServer()==null?"local":mc.getCurrentServer().ip;
        if(!scope.equals(room)){cached.clear();room=scope;}
        for(var entry:RelayClient.list("users")){
            var user=entry.getAsJsonObject();if(!user.get("account").getAsString().equals(account))continue;
            String name=user.get("nick").getAsString();net.minecraft.client.multiplayer.PlayerInfo info=null;
            try{info=mc.getConnection().getPlayerInfo(UUID.fromString(user.get("uuid").getAsString()));}catch(Exception ignored){}
            if(info==null)info=mc.getConnection().getPlayerInfo(name);
            Identifier skin=null;
            // Prefer the actual entity: skin plugins can override it independently of tab info.
            if(mc.level!=null)for(var player:mc.level.players())if(player.getGameProfile().name().equals(name)){skin=player.getSkin().body().texturePath();break;}
            if(skin==null&&info!=null)skin=info.getSkin().body().texturePath();
            if(skin!=null)cached.put(account,skin);break;
        }
        var skin=cached.get(account);if(skin==null)return false;
        int x=cx-size/2,y=cy-size/2;
        double radius=size/2.0;
        for(int from=0;from<size;){
            int inset=circleInset(from,radius),to=from+1;
            while(to<size&&circleInset(to,radius)==inset)to++;
            graphics.enableScissor(x+inset,y+from,x+size-inset,y+to);
            graphics.blit(RenderPipelines.GUI_TEXTURED,skin,x,y,8,8,size,size,8,8,64,64,-1);
            graphics.blit(RenderPipelines.GUI_TEXTURED,skin,x,y,40,8,size,size,8,8,64,64,-1);
            graphics.disableScissor();
            from=to;
        }
        return true;
    }

    private static int circleInset(int row,double radius){
        double dy=row+.5-radius;
        return (int)Math.round(radius-Math.sqrt(radius*radius-dy*dy));
    }

    private PhoneAvatars(){}
}
