package com.createfly.vaporworks.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.stb.STBTTFontinfo;
import org.lwjgl.stb.STBTruetype;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import java.nio.ByteBuffer;
import java.util.LinkedHashMap;

/** Supersampled phone text. Uses the game's STB rasterizer, without AWT or a desktop server. */
final class PhoneTypography {
    private record Line(Identifier texture,int width,int height,long touched){}
    private static final LinkedHashMap<String,Line> CACHE=new LinkedHashMap<>(64,.75f,true);
    private static STBTTFontinfo typeface;
    private static ByteBuffer fontData;
    private static final java.util.List<ByteBuffer> fallbackData=new java.util.ArrayList<>();
    private static final java.util.List<STBTTFontinfo> fallbacks=new java.util.ArrayList<>();
    private static boolean unavailable;
    private static long serial;
    static void draw(GuiGraphicsExtractor g,Font font,Component label,int x,int y,int color){draw(g,font,label.getString(),font.width(label),x,y,color);}
    static void draw(GuiGraphicsExtractor g,Font font,FormattedCharSequence label,int x,int y,int color){
        var text=new StringBuilder();label.accept((index,style,codepoint)->{text.appendCodePoint(codepoint);return true;});draw(g,font,text.toString(),font.width(label),x,y,color);
    }
    private static void initialize()throws java.io.IOException{
        if(typeface!=null)return;
        try(var in=PhoneTypography.class.getResourceAsStream("/assets/vaporworks/font/phone.ttf")){
            if(in==null)throw new java.io.IOException("Missing phone typeface");byte[] bytes=in.readAllBytes();fontData=MemoryUtil.memAlloc(bytes.length);fontData.put(bytes).flip();
            for(String name:new String[]{"symbols","emoji"})try(var fallback=PhoneTypography.class.getResourceAsStream("/assets/vaporworks/font/"+name+".ttf")){
                if(fallback!=null){byte[] bytes2=fallback.readAllBytes();var buffer=MemoryUtil.memAlloc(bytes2.length);buffer.put(bytes2).flip();var info=STBTTFontinfo.malloc();if(STBTruetype.stbtt_InitFont(info,buffer)){fallbackData.add(buffer);fallbacks.add(info);}else{info.free();MemoryUtil.memFree(buffer);}}
            }
            typeface=STBTTFontinfo.malloc();if(!STBTruetype.stbtt_InitFont(typeface,fontData))throw new java.io.IOException("Invalid phone typeface");
        }
    }
    private static STBTTFontinfo face(int point){
        if(STBTruetype.stbtt_FindGlyphIndex(typeface,point)!=0)return typeface;
        for(var f:fallbacks)if(STBTruetype.stbtt_FindGlyphIndex(f,point)!=0)return f;
        return typeface;
    }
    static NativeImage rasterImage(String text,int factor)throws java.io.IOException{
        initialize();
        int[] points=text.codePoints().toArray();float scale=STBTruetype.stbtt_ScaleForMappingEmToPixels(typeface,10*factor);float advance=0;
        try(var stack=MemoryStack.stackPush()){
            var metric=stack.mallocInt(1);var ascent=stack.mallocInt(1);STBTruetype.stbtt_GetFontVMetrics(typeface,ascent,null,null);
            for(int i=0;i<points.length;i++){
                var selected=face(points[i]);float selectedScale=STBTruetype.stbtt_ScaleForMappingEmToPixels(selected,10*factor);STBTruetype.stbtt_GetCodepointHMetrics(selected,points[i],metric,null);advance+=metric.get(0)*selectedScale;
                if(i+1<points.length&&face(points[i])==face(points[i+1]))advance+=STBTruetype.stbtt_GetCodepointKernAdvance(selected,points[i],points[i+1])*selectedScale;
            }
            int sw=Math.max(factor,(int)Math.ceil(advance)+factor),sh=13*factor,baseline=Math.round(ascent.get(0)*scale);
            var image=new NativeImage(sw,sh,true);float pen=0;var bw=stack.mallocInt(1);var bh=stack.mallocInt(1);var ox=stack.mallocInt(1);var oy=stack.mallocInt(1);
            for(int i=0;i<points.length;i++){
                var selected=face(points[i]);float selectedScale=STBTruetype.stbtt_ScaleForMappingEmToPixels(selected,10*factor);
                STBTruetype.stbtt_GetFontVMetrics(selected,ascent,null,null);int selectedBaseline=Math.round(ascent.get(0)*selectedScale);
                ByteBuffer bitmap=STBTruetype.stbtt_GetCodepointBitmap(selected,selectedScale,selectedScale,points[i],bw,bh,ox,oy);
                if(bitmap!=null)try{
                    int xx=Math.round(pen)+ox.get(0),yy=selectedBaseline+oy.get(0);
                    for(int y=0;y<bh.get(0);y++)for(int x=0;x<bw.get(0);x++)if(xx+x>=0&&xx+x<sw&&yy+y>=0&&yy+y<sh){
                        int alpha=Math.max(bitmap.get(y*bw.get(0)+x)&255,image.getPixel(xx+x,yy+y)>>>24);image.setPixel(xx+x,yy+y,alpha<<24|0xffffff);
                    }
                }finally{STBTruetype.stbtt_FreeBitmap(bitmap);}
                STBTruetype.stbtt_GetCodepointHMetrics(selected,points[i],metric,null);pen+=metric.get(0)*selectedScale;
                if(i+1<points.length&&face(points[i])==face(points[i+1]))pen+=STBTruetype.stbtt_GetCodepointKernAdvance(selected,points[i],points[i+1])*selectedScale;
            }
            return image;
        }
    }
    private static Line rasterize(String text,int factor,long now)throws java.io.IOException{
        var image=rasterImage(text,factor);int sw=image.getWidth(),sh=image.getHeight();
        Identifier id=Identifier.fromNamespaceAndPath("vaporworks","phone_type/"+(serial++));Minecraft.getInstance().getTextureManager().register(id,new PhoneSmoothTexture("Phone text",image));
        return new Line(id,sw,sh,now);
    }
    private static void draw(GuiGraphicsExtractor g,Font font,String text,int width,int x,int y,int color){
        if(text.isEmpty()||width<=0)return;
        if(!unavailable)try{
            initialize();long now=System.currentTimeMillis();double transformScale=Math.hypot(g.pose().m00(),g.pose().m01());int factor=transformScale>2?16:transformScale>1.3?8:4;String key=factor+":"+text;Line line=CACHE.get(key);
            if(line==null){
                if(CACHE.size()>=1024){var iterator=CACHE.entrySet().iterator();if(iterator.hasNext()){var old=iterator.next();if(now-old.getValue().touched()>2000){Minecraft.getInstance().getTextureManager().release(old.getValue().texture());iterator.remove();}}}
                if(CACHE.size()<4096){line=rasterize(text,factor,now);CACHE.put(key,line);}
            }else CACHE.put(key,new Line(line.texture(),line.width(),line.height(),now));
            if(line!=null){g.blit(RenderPipelines.GUI_TEXTURED,line.texture(),x,y,0,0,width,13,line.width(),line.height(),line.width(),line.height(),color);return;}
        }catch(Throwable e){unavailable=true;org.slf4j.LoggerFactory.getLogger("vaporworks").warn("Smooth phone typography unavailable",e);}
        g.text(font,PhoneTheme.label(text),x,y,color,false);
    }
    /** Fixed em size and baseline: punctuation must not grow to a full letter's height. */
    static void keyLabel(GuiGraphicsExtractor g,String text,int center,int y,int maxWidth,int color){
        if(text.isEmpty())return;
        try{
            String key="key:"+text;Line line=CACHE.get(key);
            if(line==null){line=rasterize(text,8,System.currentTimeMillis());CACHE.put(key,line);}
            float scale=Math.min(1f/8f,maxWidth/(float)line.width());
            g.pose().pushMatrix();g.pose().translate(center-line.width()*scale/2f,y);g.pose().scale(scale,scale);
            g.blit(RenderPipelines.GUI_TEXTURED,line.texture(),0,0,0,0,line.width(),line.height(),line.width(),line.height(),line.width(),line.height(),color);g.pose().popMatrix();
        }catch(java.io.IOException ignored){}
    }
    /** Center the visible glyph bounds and preserve the typeface proportions. */
    static void centered(GuiGraphicsExtractor g,Font font,String text,int center,int y,int height,int maxWidth,int color){aligned(g,font,text,center,y,height,maxWidth,color,true);}
    static void left(GuiGraphicsExtractor g,Font font,String text,int x,int y,int height,int maxWidth,int color){aligned(g,font,text,x,y,height,maxWidth,color,false);}
    private static void aligned(GuiGraphicsExtractor g,Font font,String text,int center,int y,int height,int maxWidth,int color,boolean centered){
        try{
            String key="ink:"+text;Line line=CACHE.get(key);
            if(line==null){
                try(var source=rasterImage(text,8)){
                    int x0=source.getWidth(),y0=source.getHeight(),x1=-1,y1=-1;
                    for(int py=0;py<source.getHeight();py++)for(int px=0;px<source.getWidth();px++)if((source.getPixel(px,py)>>>24)>8){x0=Math.min(x0,px);y0=Math.min(y0,py);x1=Math.max(x1,px);y1=Math.max(y1,py);}
                    if(x1<x0)return;
                    var crop=new NativeImage(x1-x0+1,y1-y0+1,true);
                    for(int py=0;py<crop.getHeight();py++)for(int px=0;px<crop.getWidth();px++)crop.setPixel(px,py,source.getPixel(x0+px,y0+py));
                    var id=Identifier.fromNamespaceAndPath("vaporworks","phone_type/"+(serial++));
                    Minecraft.getInstance().getTextureManager().register(id,new PhoneSmoothTexture("Centered phone text",crop));
                    line=new Line(id,crop.getWidth(),crop.getHeight(),System.currentTimeMillis());CACHE.put(key,line);
                }
            }
            float scale=Math.min(height/(float)line.height(),maxWidth/(float)line.width());
            g.pose().pushMatrix();g.pose().translate(center-(centered?line.width()*scale/2f:0),y);g.pose().scale(scale,scale);
            g.blit(RenderPipelines.GUI_TEXTURED,line.texture(),0,0,0,0,line.width(),line.height(),line.width(),line.height(),line.width(),line.height(),color);g.pose().popMatrix();
        }catch(java.io.IOException error){draw(g,font,PhoneTheme.label(text),center-(centered?font.width(PhoneTheme.label(text))/2:0),y,color);}
    }
    static void clear(){for(var line:CACHE.values())Minecraft.getInstance().getTextureManager().release(line.texture());CACHE.clear();}
    private PhoneTypography(){}
}
