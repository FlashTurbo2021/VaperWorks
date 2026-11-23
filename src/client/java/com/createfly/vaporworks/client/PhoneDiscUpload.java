package com.createfly.vaporworks.client;

import com.createfly.vaporworks.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import java.nio.file.*;
import java.io.*;
import java.util.*;

/** Acknowledged streaming: at most one small chunk is in flight. */
final class PhoneDiscUpload {
    private static UUID id;
    private static InputStream input;
    private static int size,sent;
    static String status="";
    static boolean busy(){return id!=null;}
    static void start(Path file,int slot,String name) {
        if(busy())return;
        try {
            if(!ClientPlayNetworking.canSend(PhonePayload.DiscStart.TYPE))throw new IOException("Обновите Vaporworks на сервере");
            String extension=extension(file);
            long bytes=Files.size(file);
            if(bytes<1||bytes>PhoneDiscUploads.MAX_SIZE)throw new IOException("Выберите MP3/OGG до 20 МБ");
            if(name.isBlank()||name.length()>64)throw new IOException("Введите название записи");
            input=Files.newInputStream(file);size=(int)bytes;sent=0;id=UUID.randomUUID();status="Загрузка…";
            PhoneNetwork.send(new PhonePayload.DiscStart(id,slot,name.strip(),extension,size));
        }catch(Exception e){reset();status=e instanceof IOException?e.getMessage():"Не удалось открыть файл";}
    }
    static String extension(Path file) throws IOException {
        String value=file.getFileName().toString().toLowerCase(Locale.ROOT);
        if(value.endsWith(".mp3"))return "mp3";if(value.endsWith(".ogg"))return "ogg";
        throw new IOException("Поддерживаются MP3 и OGG");
    }
    static void receive(PhonePayload.DiscProgress progress) {
        if(id==null||!id.equals(progress.id()))return;
        status=progress.status();
        if(progress.done()){reset();return;}
        if(progress.offset()!=sent){cancel();status="Ошибка передачи файла";return;}
        if(sent==size){closeInput();return;}
        try {
            byte[] bytes=input.readNBytes(Math.min(PhoneDiscUploads.CHUNK,size-sent));
            if(bytes.length<1)throw new EOFException();
            PhoneNetwork.send(new PhonePayload.DiscChunk(id,sent,bytes));sent+=bytes.length;
            status="Загрузка: "+(sent*100L/size)+"%";
        }catch(IOException e){cancel();status="Не удалось прочитать файл";}
    }
    static void cancel(){if(busy()&&Minecraft.getInstance().getConnection()!=null)PhoneNetwork.send(new PhonePayload.Action("disccancel","","",0));reset();}
    static void reset(){closeInput();id=null;size=sent=0;}
    private static void closeInput(){try{if(input!=null)input.close();}catch(IOException ignored){}input=null;}
    private PhoneDiscUpload(){}
}
