package com.createfly.vaporworks.clientonly;
import com.google.gson.*;
import java.nio.file.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.util.*;

final class PhotoMessagesTest {
    static void require(boolean condition,String why){if(!condition)throw new AssertionError(why);}
    static JsonObject message(String part,String sender){var m=new JsonObject();m.addProperty("body",part);m.addProperty("sender",sender);m.addProperty("target","bob");m.addProperty("at",1);return m;}
    static void run()throws Exception {
        Path dir=Files.createTempDirectory("vw-photo-test"),source=dir.resolve("source.png"),cache=dir.resolve("received");
        var image=new BufferedImage(1200,800,BufferedImage.TYPE_INT_RGB);var random=new Random(4);for(int y=0;y<800;y++)for(int x=0;x<1200;x++)image.setRGB(x,y,random.nextInt());ImageIO.write(image,"png",source.toFile());
        var parts=PhotoMessages.encode(source);require(parts.size()>1&&parts.size()<=38,"Bounded multipart photo");
        var messages=new JsonArray();for(int i=parts.size()-1;i>=0;i--){require(parts.get(i).length()<=2000,"Relay message limit");messages.add(message(parts.get(i),"alice"));}
        messages.add(message(parts.getFirst(),"alice"));
        var photos=PhotoMessages.decode(messages,cache);require(photos.size()==1,"Out-of-order and duplicate parts yield one photo");
        String id=photos.getFirst().ref().substring(PhotoMessages.REF.length());var decoded=ImageIO.read(cache.resolve(id+".png").toFile());require(decoded!=null&&decoded.getWidth()<=640,"Received photo is readable");
        require(PhotoMessages.decode(messages,cache).size()==1,"Persisted photo survives re-read");
        var incomplete=messages.deepCopy();incomplete.remove(0);require(PhotoMessages.decode(incomplete,dir.resolve("incomplete")).isEmpty(),"Partial upload is not displayed");
        var split=messages.deepCopy();split.get(0).getAsJsonObject().addProperty("sender","mallory");require(PhotoMessages.decode(split,dir.resolve("split")).isEmpty(),"Parts from different senders cannot mix");
        var forged=messages.deepCopy();String body=forged.get(0).getAsJsonObject().get("body").getAsString();forged.get(0).getAsJsonObject().addProperty("body",body.substring(0,body.length()-4)+"AAAA");require(PhotoMessages.decode(forged,dir.resolve("forged")).isEmpty(),"Checksum rejects altered attachment");
        var hostile=new JsonArray();hostile.add(message(PhotoMessages.PREFIX+"a".repeat(64)+":0:99999999:AAAA","mallory"));require(PhotoMessages.decode(hostile,cache).isEmpty(),"Oversized part count rejected");
        require(PhotoMessages.path(PhotoMessages.REF+"../escape")==null,"Cache traversal rejected");
        System.out.println("PASS: photo transport bounds, reconstruction, persistence, isolation and checksum");
    }
}
