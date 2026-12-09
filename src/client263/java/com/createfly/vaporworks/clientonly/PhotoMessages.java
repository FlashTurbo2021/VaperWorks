package com.createfly.vaporworks.clientonly;

import com.google.gson.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import javax.imageio.ImageIO;

/** Bounded photo attachments over the existing authenticated message transport. */
public final class PhotoMessages {
    public static final String PREFIX="[vw-photo:1]", REF="relay-photo:";
    private static final int PART=1700, MAX_PARTS=38;
    static final int MAX_BYTES=48_000;
    public record Photo(JsonObject message,String ref,int seconds){}
    public static List<String> encode(Path source)throws Exception {
        if(Files.size(source)>32_000_000)throw new IOException("Фото больше 32 МБ");
        BufferedImage image;
        try(var in=ImageIO.createImageInputStream(source.toFile())){
            var readers=ImageIO.getImageReaders(in);if(!readers.hasNext())throw new IOException("Не удалось прочитать фото");
            var reader=readers.next();try{reader.setInput(in);if(reader.getWidth(0)>8192||reader.getHeight(0)>8192)throw new IOException("Фото слишком большое");image=reader.read(0);}finally{reader.dispose();}
        }
        byte[] bytes=null;
        for(int edge:new int[]{640,480,320,240,160,120,80}){
            double scale=Math.min(1,edge/(double)Math.max(image.getWidth(),image.getHeight()));
            var resized=new BufferedImage(Math.max(1,(int)(image.getWidth()*scale)),Math.max(1,(int)(image.getHeight()*scale)),BufferedImage.TYPE_INT_RGB);
            var g=resized.createGraphics();try{g.drawImage(image,0,0,resized.getWidth(),resized.getHeight(),null);}finally{g.dispose();}
            var out=new ByteArrayOutputStream();ImageIO.write(resized,"png",out);bytes=out.toByteArray();if(bytes.length+64<=MAX_BYTES)break;
        }
        if(bytes==null||bytes.length+64>MAX_BYTES)throw new IOException("Не удалось уменьшить фото для отправки");
        return parts(uniquePng(bytes));
    }
    // A valid ancillary PNG chunk gives each send a distinct content hash while
    // keeping the original image and the existing attachment protocol intact.
    private static byte[] uniquePng(byte[] png)throws IOException {
        byte[] payload=("VaporworksSend\0"+UUID.randomUUID()).getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);
        byte[] type={'t','E','X','t'};
        var out=new ByteArrayOutputStream(png.length+payload.length+12);
        var data=new DataOutputStream(out);
        data.write(png,0,png.length-12);data.writeInt(payload.length);data.write(type);data.write(payload);
        var crc=new java.util.zip.CRC32();crc.update(type);crc.update(payload);data.writeInt((int)crc.getValue());
        data.write(png,png.length-12,12);return out.toByteArray();
    }
    public static boolean isAttachment(String body){return body.startsWith(PREFIX)||body.startsWith(RoundMessages.PREFIX);}
    public static List<String> roundParts(byte[] bytes)throws Exception {return parts(bytes,RoundMessages.PREFIX);}
    static List<String> parts(byte[] bytes)throws Exception {return parts(bytes,PREFIX);}
    private static List<String> parts(byte[] bytes,String prefix)throws Exception {
        if(bytes.length>MAX_BYTES)throw new IOException("Photo limit");
        String data=Base64.getEncoder().encodeToString(bytes),id=hash(bytes);int count=(data.length()+PART-1)/PART;
        var result=new ArrayList<String>();for(int i=0;i<count;i++)result.add(prefix+id+":"+i+":"+count+":"+data.substring(i*PART,Math.min(data.length(),(i+1)*PART)));return result;
    }
    public static Path path(String ref){if(!ref.startsWith(REF)||!ref.substring(REF.length()).matches("[0-9a-f]{64}"))return null;return RelayClient.DIR.resolve("photos").resolve(ref.substring(REF.length())+".png");}
    public static Path roundPath(String ref){
        boolean voice=ref.startsWith(RoundMessages.VOICE_REF);
        String prefix=voice?RoundMessages.VOICE_REF:RoundMessages.REF;
        if(!ref.startsWith(prefix)||!ref.substring(prefix.length()).matches("[0-9a-f]{64}"))return null;
        Path cache=RelayClient.DIR.resolve("photos"),packed=cache.resolve(ref.substring(prefix.length())+".vwm");
        return voice||Files.isRegularFile(packed)?packed:cache.resolve(ref.substring(prefix.length())+".jpg");
    }
    private static String hash(byte[] data)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));}
    private static final class Assembly {final JsonObject message;final String[] parts;boolean invalid;Assembly(JsonObject m,int count){message=m;parts=new String[count];}}
    public static List<Photo> decode(JsonArray messages,Path cache){return decode(messages,cache,false);}
    public static List<Photo> decodeRounds(JsonArray messages,Path cache){return decode(messages,cache,true);}
    private static List<Photo> decode(JsonArray messages,Path cache,boolean round){
        String prefix=round?RoundMessages.PREFIX:PREFIX;
        String ref=round?RoundMessages.REF:REF;
        var assemblies=new LinkedHashMap<String,Assembly>();
        for(var value:messages)try{
            var m=value.getAsJsonObject();String body=m.get("body").getAsString();if(!body.startsWith(prefix)||body.length()>2000)continue;
            String[] p=body.substring(prefix.length()).split(":",4);if(p.length!=4||!p[0].matches("[0-9a-f]{64}"))continue;
            int index=Integer.parseInt(p[1]),count=Integer.parseInt(p[2]);if(count<1||count>MAX_PARTS||index<0||index>=count||p[3].length()>PART)continue;
            String key=m.get("sender").getAsString()+"|"+m.get("target").getAsString()+"|"+p[0];
            var a=assemblies.computeIfAbsent(key,k->new Assembly(m,count));if(a.parts.length!=count){a.invalid=true;continue;}
            if(a.parts[index]!=null&&!a.parts[index].equals(p[3]))a.invalid=true;else a.parts[index]=p[3];
        }catch(RuntimeException ignored){}
        var photos=new ArrayList<Photo>();for(var entry:assemblies.entrySet())try{
            var a=entry.getValue();if(a.invalid||Arrays.stream(a.parts).anyMatch(Objects::isNull))continue;
            String id=entry.getKey().substring(entry.getKey().lastIndexOf('|')+1);
            byte[] data=Base64.getDecoder().decode(String.join("",a.parts));
            if(data.length>MAX_BYTES||!hash(data).equals(id))continue;
            RoundMessages.Clip clip=round?RoundMessages.unpack(data):null;
            boolean voice=clip!=null&&clip.atlas().length==0;
            String extension=clip==null?".png":clip.audio().length==0?".jpg":".vwm";
            Path destination=cache.resolve(id+extension);
            if(!Files.exists(destination)){
                if(clip==null){
                    try(var in=ImageIO.createImageInputStream(new ByteArrayInputStream(data))){
                        var readers=ImageIO.getImageReaders(in);if(!readers.hasNext())continue;
                        var reader=readers.next();
                        try{reader.setInput(in);if(reader.getWidth(0)>640||reader.getHeight(0)>640)continue;}
                        finally{reader.dispose();}
                    }
                }
                Files.createDirectories(cache);Files.write(destination,data,StandardOpenOption.CREATE_NEW);
            }
            photos.add(new Photo(a.message,(voice?RoundMessages.VOICE_REF:ref)+id,clip==null?0:clip.seconds()));
        }catch(Exception ignored){}
        return photos;
    }
    private PhotoMessages(){}
}
