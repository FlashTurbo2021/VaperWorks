package com.createfly.vaporworks.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import com.mojang.blaze3d.platform.NativeImage;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.io.*;
import java.util.*;

/** Local images are validated before decoding, cropped to the screen and kept across launches. */
final class PhoneWallpapers {
    static final int COUNT=12;
    static final Path DIRECTORY=FabricLoader.getInstance().getConfigDir().resolve("vaporworks-wallpapers");
    private static final Map<String,Identifier> TEXTURES=new HashMap<>();
    static List<String> files(){try{Files.createDirectories(DIRECTORY);try(var s=Files.list(DIRECTORY)){return s.filter(p->p.getFileName().toString().matches("[a-f0-9-]+\\.png")).map(p->p.getFileName().toString()).sorted().toList();}}catch(IOException e){return List.of();}}
    static String importFile(Path source)throws IOException {
        if(!Files.isRegularFile(source)||Files.size(source)>20*1024*1024)throw new IOException("Выберите изображение до 20 МБ");
        BufferedImage decoded;
        try(var in=ImageIO.createImageInputStream(source.toFile())){
            if(in==null)throw new IOException("Не удалось прочитать файл");var readers=ImageIO.getImageReaders(in);if(!readers.hasNext())throw new IOException("Нужен файл PNG или JPG");var reader=readers.next();
            try{String format=reader.getFormatName();if(!format.equalsIgnoreCase("png")&&!format.equalsIgnoreCase("jpeg")&&!format.equalsIgnoreCase("jpg"))throw new IOException("Нужен файл PNG или JPG");reader.setInput(in);int w=reader.getWidth(0),h=reader.getHeight(0);if(w<32||h<32||(long)w*h>32_000_000)throw new IOException("Размер изображения: от 32 пикселей, до 32 Мп");decoded=reader.read(0);}finally{reader.dispose();}
        }
        var out=new BufferedImage(472,880,BufferedImage.TYPE_INT_ARGB);var g=out.createGraphics();
        try{g.setClip(new java.awt.geom.RoundRectangle2D.Float(0,0,472,880,96,96));g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC);double scale=Math.max(472.0/decoded.getWidth(),880.0/decoded.getHeight());int w=(int)Math.ceil(decoded.getWidth()*scale),h=(int)Math.ceil(decoded.getHeight()*scale);g.drawImage(decoded,(472-w)/2,(880-h)/2,w,h,null);}finally{g.dispose();decoded.flush();}
        Files.createDirectories(DIRECTORY);String name=UUID.randomUUID()+".png";Path file=DIRECTORY.resolve(name);try{if(!ImageIO.write(out,"png",file.toFile()))throw new IOException("Не удалось сохранить обои");}finally{out.flush();}return name;
    }
    static Identifier handTexture(PhoneTheme theme, String builtin) {
        if (filesSafe(theme.customWallpaper)) {
            String key = "hand/" + theme.customWallpaper;
            var id = TEXTURES.get(key);
            if (id != null) return id;
            try (var in = Files.newInputStream(DIRECTORY.resolve(theme.customWallpaper))) {
                id = Identifier.fromNamespaceAndPath("vaporworks", "phone_wallpaper/" + key);
                Minecraft.getInstance().getTextureManager().register(id, new PhoneSmoothTexture("Handset wallpaper", NativeImage.read(in)));
                TEXTURES.put(key, id);
                return id;
            } catch (IOException ignored) {
                // Use the built-in wallpaper when the custom file was removed.
            }
        }
        return Identifier.fromNamespaceAndPath("vaporworks", "textures/gui/phone/" + builtin + ".png");
    }

    static void draw(GuiGraphicsExtractor g,PhoneTheme theme,int x,int y,int w,int h){
        Identifier id=null;boolean custom=theme.customWallpaper!=null&&filesSafe(theme.customWallpaper);
        if(custom){
            id=TEXTURES.get(theme.customWallpaper+":"+PhoneStyle.screenRadius(theme.device));
            if(id==null)try{
                var image=NativeImage.read(Files.readAllBytes(DIRECTORY.resolve(theme.customWallpaper)));
                id=Identifier.fromNamespaceAndPath("vaporworks","phone_wallpaper/r"+PhoneStyle.screenRadius(theme.device)+"/"+theme.customWallpaper);
                Minecraft.getInstance().getTextureManager().register(id,new PhoneSmoothTexture("Phone wallpaper",rounded(image,PhoneStyle.screenRadius(theme.device))));TEXTURES.put(theme.customWallpaper+":"+PhoneStyle.screenRadius(theme.device),id);
            }catch(Exception ignored){custom=false;}
        }
        if(!custom){String builtin=PhoneStyle.pixel(theme.device)&&theme.wallpaper==0?"wallpaper_pixel":"wallpaper"+Math.floorMod(theme.wallpaper,COUNT);String key="builtin_"+builtin+"_r"+PhoneStyle.screenRadius(theme.device);id=TEXTURES.get(key);if(id==null){
            Identifier source=Identifier.fromNamespaceAndPath("vaporworks","textures/gui/phone/"+builtin+".png");
            try(var in=Minecraft.getInstance().getResourceManager().open(source)){var image=rounded(NativeImage.read(in),PhoneStyle.screenRadius(theme.device));id=Identifier.fromNamespaceAndPath("vaporworks","phone_wallpaper/"+key);Minecraft.getInstance().getTextureManager().register(id,new PhoneSmoothTexture("Rounded phone wallpaper",image));TEXTURES.put(key,id);}catch(Exception e){id=source;}
        }}
        int sw=custom?472:944,sh=custom?880:1760;
        g.blit(RenderPipelines.GUI_TEXTURED,id,x,y,0,0,w,h,sw,sh,sw,sh);
    }
    static void foldable(GuiGraphicsExtractor g,PhoneTheme theme,int x,int y,int width,int height,int radius){
        String custom=theme.customWallpaper;
        boolean own=custom!=null&&filesSafe(custom);
        String builtin=PhoneStyle.pixel(theme.device)&&theme.wallpaper==0?"wallpaper_pixel":"wallpaper"+Math.floorMod(theme.wallpaper,COUNT);
        String file=own?custom:builtin+".png";
        String key="foldable/"+width+"x"+height+"/"+radius+"/"+file;
        Identifier texture=TEXTURES.get(key);
        if(texture==null){
            try(var in=own?Files.newInputStream(DIRECTORY.resolve(file)):
                    Minecraft.getInstance().getResourceManager().open(Identifier.fromNamespaceAndPath("vaporworks","textures/gui/phone/"+file));
                var source=NativeImage.read(in)){
                int w=source.getWidth(),h=source.getHeight();
                double fill=Math.max(width/(double)w,height/(double)h);
                int cropWidth=Math.min(w,(int)Math.ceil(width/fill)),cropHeight=Math.min(h,(int)Math.ceil(height/fill));
                var image=new NativeImage(width*2,height*2,true);
                source.resizeSubRectTo((w-cropWidth)/2,(h-cropHeight)/2,cropWidth,cropHeight,image);
                maskCorners(image,radius*2.0);
                texture=Identifier.fromNamespaceAndPath("vaporworks","phone_wallpaper/"+key);
                Minecraft.getInstance().getTextureManager().register(texture,new PhoneSmoothTexture("Foldable wallpaper",image));
                TEXTURES.put(key,texture);
            }catch(IOException failure){draw(g,theme,x,y,width,height);return;}
        }
        g.blit(RenderPipelines.GUI_TEXTURED,texture,x,y,0,0,width,height,width*2,height*2,width*2,height*2);
    }
    static void drawDesktop(GuiGraphicsExtractor g,PhoneTheme theme,int x,int y,int w,int h){
        if(theme.customWallpaper!=null&&filesSafe(theme.customWallpaper)){draw(g,theme,x,y,w,h);return;}
        var id=Identifier.fromNamespaceAndPath("vaporworks","textures/gui/desktop/aurora.png");
        g.blit(RenderPipelines.GUI_TEXTURED,id,x,y,0,0,w,h,1,1,1,1);
    }
    private static final Map<String,Integer> FOREGROUNDS=new HashMap<>();
    static int foreground(PhoneTheme theme){
        String key=theme.device+":"+theme.wallpaper+":"+theme.customWallpaper;
        return FOREGROUNDS.computeIfAbsent(key,k->{
            String builtin=PhoneStyle.pixel(theme.device)&&theme.wallpaper==0?"wallpaper_pixel":"wallpaper"+Math.floorMod(theme.wallpaper,COUNT);
            try(var in=filesSafe(theme.customWallpaper==null?"":theme.customWallpaper)?Files.newInputStream(DIRECTORY.resolve(theme.customWallpaper)):Minecraft.getInstance().getResourceManager().open(Identifier.fromNamespaceAndPath("vaporworks","textures/gui/phone/"+builtin+".png"));var image=NativeImage.read(in)){
                double light=0;int count=0;
                for(int y=16;y<image.getHeight()/3;y+=32)for(int x=16;x<image.getWidth();x+=32){int c=image.getPixel(x,y);light+=(c>>16&255)*.2126+(c>>8&255)*.7152+(c&255)*.0722;count++;}
                return count>0&&light/count>155?0xff20372e:0xfff1f6f0;
            }catch(Exception e){return 0xffffffff;}
        });
    }
    private static final Map<String,Integer> ACCENTS=new HashMap<>();
    static int accent(PhoneTheme theme){
        String key=theme.device+":"+theme.wallpaper+":"+theme.customWallpaper;
        if(PhoneStyle.pixel(theme.device)&&theme.wallpaper==0&&(theme.customWallpaper==null||theme.customWallpaper.isEmpty()))return 0xff739883;
        return ACCENTS.computeIfAbsent(key,k->{
            try(var in=filesSafe(theme.customWallpaper==null?"":theme.customWallpaper)?Files.newInputStream(DIRECTORY.resolve(theme.customWallpaper)):Minecraft.getInstance().getResourceManager().open(Identifier.fromNamespaceAndPath("vaporworks","textures/gui/phone/wallpaper"+Math.floorMod(theme.wallpaper,COUNT)+".png"));var image=NativeImage.read(in)){
                double r=0,g=0,b=0,total=0;
                for(int y=0;y<image.getHeight();y+=16)for(int x=0;x<image.getWidth();x+=16){int c=image.getPixel(x,y);if((c>>>24)<128)continue;int cr=c>>16&255,cg=c>>8&255,cb=c&255;double weight=1+Math.max(cr,Math.max(cg,cb))-Math.min(cr,Math.min(cg,cb));r+=cr*weight;g+=cg*weight;b+=cb*weight;total+=weight;}
                if(total==0)return 0xff3172ed;
                r/=total;g/=total;b/=total;double max=Math.max(r,Math.max(g,b)),scale=max>0?158/max:1;
                return 0xff000000|((int)(r*scale)<<16)|((int)(g*scale)<<8)|(int)(b*scale);
            }catch(Exception e){return 0xff3172ed;}
        });
    }
    private static NativeImage rounded(NativeImage image,int radius){
        maskCorners(image,image.getWidth()*radius/236.0);
        return image;
    }
    private static void maskCorners(NativeImage image,double r){
        int w=image.getWidth(),h=image.getHeight();
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            double dx=Math.max(r-x-.5,x+.5-(w-r)),dy=Math.max(r-y-.5,y+.5-(h-r));
            if(dx>0&&dy>0){double coverage=Math.clamp(r-Math.hypot(dx,dy)+.5,0,1);int pixel=image.getPixel(x,y),alpha=(int)((pixel>>>24)*coverage);image.setPixel(x,y,(pixel&0xffffff)|(alpha<<24));}
        }
    }
    private static boolean filesSafe(String name){return name.matches("[a-f0-9-]+\\.png")&&Files.isRegularFile(DIRECTORY.resolve(name));}
    private PhoneWallpapers(){}
}
