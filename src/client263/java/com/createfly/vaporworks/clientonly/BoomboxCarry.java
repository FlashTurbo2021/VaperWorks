package com.createfly.vaporworks.clientonly;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.item.*;
import java.util.*;

/** Inventory carry is private vanilla state, shared only as a cosmetic relay heartbeat. */
public final class BoomboxCarry {
    public record View(boolean on,boolean paused,String title,int seconds,float amplitude,int strap){}
    private static final View OFF=new View(false,false,"",0,0,0x30363b);
    private record Remote(Catalog.Device device,View view,long expires){}
    public static View view(net.minecraft.world.entity.ItemOwner owner){
        var mc=Minecraft.getInstance();
        if(owner==mc.player||owner instanceof net.minecraft.world.entity.decoration.ItemFrame frame&&mc.player!=null&&frame.distanceToSqr(mc.player)<=36)
            return new View(BoomboxAudio.loaded(),!BoomboxAudio.playing(),BoomboxAudio.title,BoomboxAudio.seconds(),BoomboxAudio.amplitude(),com.createfly.vaporworks.client.PhoneClient.strapColor());
        if(owner instanceof Avatar avatar){var remote=REMOTE.get(avatar.getUUID());if(remote!=null&&remote.expires()>System.currentTimeMillis())return remote.view();}
        return OFF;
    }
    private static final Map<UUID,Remote> REMOTE=new HashMap<>();
    private static Object world;
    private static String last="";
    private static long next;
    private static boolean boombox(ItemStack stack){var d=ClientMod.device(stack);return d!=null&&d.model().kind().equals("boombox");}
    private static ItemStack inventory(Minecraft mc){
        if(mc.player==null)return ItemStack.EMPTY;
        var inv=mc.player.getInventory();for(int i=0;i<inv.getContainerSize();i++)if(boombox(inv.getItem(i)))return inv.getItem(i);
        return ItemStack.EMPTY;
    }
    public static ItemStack stack(Avatar entity){
        if(boombox(entity.getMainHandItem())||boombox(entity.getOffhandItem()))return ItemStack.EMPTY;
        var mc=Minecraft.getInstance();if(entity==mc.player)return inventory(mc);
        var r=REMOTE.get(entity.getUUID());if(r==null||r.expires()<System.currentTimeMillis())return ItemStack.EMPTY;
        var stack=new ItemStack(Items.IRON_INGOT);stack.set(DataComponents.CUSTOM_NAME,Component.literal(r.device().name()));return stack;
    }
    public static void remote(UUID uuid,Catalog.Device device,String phase){
        if(phase.equals("cancel"))REMOTE.remove(uuid);
        else if(phase.equals("bind")&&(REMOTE.size()<128||REMOTE.containsKey(uuid)))REMOTE.put(uuid,new Remote(device,OFF,System.currentTimeMillis()+6500));
    }
    public static void remote(UUID uuid,Catalog.Device device,String phase,JsonObject data){
        remote(uuid,device,phase);if(!phase.equals("bind")||!REMOTE.containsKey(uuid)||!data.has("boombox"))return;
        try{var b=data.getAsJsonObject("boombox");String title=b.get("title").getAsString();
            var view=new View(b.get("on").getAsBoolean(),b.get("paused").getAsBoolean(),title.substring(0,Math.min(100,title.length())),Math.clamp(b.get("seconds").getAsInt(),0,36000),(float)Math.clamp(b.get("amplitude").getAsDouble(),0,1),b.get("strap").getAsInt()&0xffffff);
            REMOTE.put(uuid,new Remote(device,view,System.currentTimeMillis()+6500));
        }catch(RuntimeException ignored){}
    }
    public static void tick(Minecraft mc){
        if(world!=mc.level){world=mc.level;REMOTE.clear();last="";next=0;}
        if(mc.level==null||mc.player==null)return;
        long now=System.currentTimeMillis();REMOTE.values().removeIf(r->r.expires()<now);
        var d=ClientMod.device(inventory(mc));String current=d==null?"":d.name();
        if(current.equals(last)&&now<next)return;
        if(!current.isEmpty()||!last.isEmpty()){
            JsonObject p=new JsonObject();p.addProperty("op","puff");p.addProperty("phase",current.isEmpty()?"cancel":"bind");p.addProperty("device",current.isEmpty()?last:current);p.addProperty("ticks",0);
            var v=view(mc.player);JsonObject visual=new JsonObject();visual.addProperty("on",v.on());visual.addProperty("paused",v.paused());visual.addProperty("title",v.title().substring(0,Math.min(100,v.title().length())));visual.addProperty("seconds",v.seconds());visual.addProperty("amplitude",v.amplitude());visual.addProperty("strap",v.strap());p.add("boombox",visual);
            p.addProperty("dimension",mc.level.dimension().identifier().toString());p.addProperty("uuid",mc.player.getUUID().toString());
            if(!RelayClient.endpoint.isEmpty()&&!RelayClient.room.isEmpty())RelayClient.send(p);
        }
        last=current;next=now+2000;
    }
    private BoomboxCarry(){}
}
