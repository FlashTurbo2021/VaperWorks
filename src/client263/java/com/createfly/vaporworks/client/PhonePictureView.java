package com.createfly.vaporworks.client;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import com.mojang.blaze3d.platform.NativeImage;
import java.nio.file.*;
import java.util.*;
/** Local screenshots, no server photo items or camera access. */
final class PhonePictureView {
    private record Picture(Identifier id,int width,int height){}
    private static final Map<String,Picture> images=new LinkedHashMap<>(16,.75f,true);
    private static long scanned;
    private static List<String> files=List.of();
    static void invalidateFiles(){scanned=0;}
    private static Path directory(){return Minecraft.getInstance().gameDirectory.toPath().resolve("screenshots");}
    static List<String> files(){if(System.currentTimeMillis()-scanned<2000)return files;scanned=System.currentTimeMillis();try(var paths=Files.list(directory())){files=paths.filter(p->p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png")).sorted(Comparator.reverseOrder()).map(p->p.getFileName().toString()).toList();}catch(Exception e){files=List.of();}return files;}
    static void draw(GuiGraphicsExtractor g,Font font,String name,int x,int y,int w,int h){
        try{Path path=com.createfly.vaporworks.clientonly.PhotoMessages.path(name);if(path==null){path=directory().resolve(name).normalize();if(!path.getParent().equals(directory().normalize())||!files().contains(name))return;}
            Picture picture=images.get(name);if(picture==null){if(Files.size(path)>32_000_000)return;NativeImage image;try(var in=Files.newInputStream(path)){image=NativeImage.read(in);}if(image.getWidth()>8192||image.getHeight()>8192){image.close();return;}
                var id=Identifier.fromNamespaceAndPath("vaporworks","phone_photo/"+UUID.randomUUID());picture=new Picture(id,image.getWidth(),image.getHeight());Minecraft.getInstance().getTextureManager().register(id,new PhoneSmoothTexture("Phone screenshot",image));images.put(name,picture);if(images.size()>24){var it=images.entrySet().iterator();var old=it.next();Minecraft.getInstance().getTextureManager().release(old.getValue().id());it.remove();}}
            float scale=Math.min(w/(float)picture.width(),h/(float)picture.height());int dw=Math.round(picture.width()*scale),dh=Math.round(picture.height()*scale);
            g.blit(RenderPipelines.GUI_TEXTURED,picture.id(),x+(w-dw)/2,y+(h-dh)/2,0,0,dw,dh,picture.width(),picture.height(),picture.width(),picture.height(),-1);
        }catch(Exception e){g.text(font,"Не удалось открыть фото",x,y,0xffffb9b9,false);}
    }
    static void clear(){for(var p:images.values())Minecraft.getInstance().getTextureManager().release(p.id());images.clear();}
}
