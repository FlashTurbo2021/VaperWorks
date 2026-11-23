package com.createfly.vaporworks.client;

import com.createfly.vaporworks.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Main-thread state machine, with bounded camera/audio callbacks. */
final class PhoneRoundClient {
    static String phase="idle",status="";static volatile String failure;
    static volatile long started;static volatile boolean recording;static long playing;
    static PhoneRoundData media;static volatile byte[] image;
    private static PhoneRoundCamera camera;private static UUID transfer;private static String target;
    private static byte[] upload;private static ByteArrayOutputStream download;private static int downloadSize;
    private static final List<PhoneRoundData.Frame> video=new ArrayList<>(),audio=new ArrayList<>();
    private static final AtomicBoolean encoding=new AtomicBoolean();private static volatile long lastFrame;private static int total;private static long touched;
    static boolean start(String recipient){
        reset();
        if(!ClientPlayNetworking.canSend(PhonePayload.Round.UP)){status="Обновите Vaporworks на сервере";return false;}
        if(!FabricLoader.getInstance().isModLoaded("webcam")){status="Нужен мод Webcam";return false;}
        if(!FabricLoader.getInstance().isModLoaded("voicechat")){status="Нужен Simple Voice Chat";return false;}
        if(!PhoneClient.comms.state.phase().equals("idle")||PhoneClient.comms.state.recording()){status="Завершите звонок или голосовую запись";return false;}
        target=recipient;started=System.nanoTime();phase="recording";recording=true;
        try{PhoneRoundSound.begin();camera=new PhoneRoundCamera();PhoneClient.capture=true;status="Запись · до 30 секунд";return true;}catch(Throwable e){reset();status=e instanceof IllegalStateException?e.getMessage():"Камера или микрофон недоступны";return false;}
    }
    static int elapsed(){return Math.clamp((int)((System.nanoTime()-started)/1_000_000),0,30000);}
    static void camera(int width,int height,byte[] rgba){
        long now=System.nanoTime();if(!recording||now-lastFrame<100_000_000L||width<1||height<1||rgba.length!=(long)width*height*4||!encoding.compareAndSet(false,true))return;
        lastFrame=now;int time=elapsed();long session=started;
        Thread.ofVirtual().start(()->{try{var image=new BufferedImage(256,256,BufferedImage.TYPE_INT_RGB);int side=Math.min(width,height),ox=(width-side)/2,oy=(height-side)/2;for(int y=0;y<256;y++)for(int x=0;x<256;x++){int i=((oy+y*side/256)*width+ox+x*side/256)*4;image.setRGB(x,y,((rgba[i]&255)<<16)|((rgba[i+1]&255)<<8)|(rgba[i+2]&255));}var out=new ByteArrayOutputStream();ImageIO.write(image,"jpg",out);byte[] bytes=out.toByteArray();synchronized(video){if(recording&&started==session&&video.size()<300&&reserve(bytes.length)){video.add(new PhoneRoundData.Frame(time,bytes));PhoneRoundClient.image=bytes;}}}catch(Exception e){failure="Ошибка записи камеры";}finally{encoding.set(false);}});
    }
    private static synchronized boolean reserve(int size){if(total+size>PhoneRoundData.MAX_SIZE-20000){failure="Достигнут предел размера записи";return false;}total+=size+8;return true;}
    static void audio(byte[] bytes){if(!recording||bytes.length<1||bytes.length>4096)return;synchronized(audio){if(recording&&audio.size()<1500&&reserve(bytes.length))audio.add(new PhoneRoundData.Frame(elapsed(),bytes));}}
    static void finish(){
        recording=false;PhoneClient.capture=false;if(camera!=null){camera.close();camera=null;}PhoneRoundSound.end();
        synchronized(video){synchronized(audio){if(video.isEmpty()||audio.isEmpty()){status=video.isEmpty()?"Нет кадров с камеры. Проверьте Webcam":"Нет звука с микрофона";phase="failed";return;}media=new PhoneRoundData(Math.max(100,elapsed()),video,audio);}}
        phase="preview";status="Предпросмотр · отправить или переснять";image=media.video().getFirst().bytes();
    }
    static void play(){if(media==null)return;try{playing=System.nanoTime();PhoneRoundSound.play(media,playing);status="Воспроизведение";}catch(Exception e){playing=0;status=e.getMessage();}}
    static void stop(){playing=0;if(FabricLoader.getInstance().isModLoaded("voicechat"))PhoneRoundSound.stop();}
    static void send(){if(media==null||!phase.equals("preview"))return;if(!ClientPlayNetworking.canSend(PhonePayload.Round.UP)){status="Сервер не поддерживает кружки";return;}stop();try{upload=media.encode();transfer=UUID.randomUUID();phase="upload";status="Отправка…";touched=System.currentTimeMillis();packet("start",target,upload.length,new byte[0]);}catch(IOException e){status=e.getMessage();}}
    static void open(String ref){reset();if(!ClientPlayNetworking.canSend(PhonePayload.Round.UP)){phase="failed";status="Сервер не поддерживает кружки";return;}try{transfer=UUID.fromString(ref);phase="download";status="Загрузка кружка…";download=new ByteArrayOutputStream();touched=System.currentTimeMillis();packet("get","",0,new byte[0]);}catch(IllegalArgumentException e){status="Неверный кружок";phase="failed";}}
    private static void packet(String op,String text,int value,byte[] bytes){PhoneNetwork.send(new PhonePayload.Round(op,transfer,text,value,bytes));}
    private static void chunk(int offset){int end=Math.min(upload.length,offset+24576);if(offset<end)packet("chunk","",offset,Arrays.copyOfRange(upload,offset,end));}
    static void receive(PhonePayload.Round p){
        if(p.operation().equals("s_ready")&&phase.equals("upload")){transfer=p.id();chunk(0);return;}
        if(transfer==null||!transfer.equals(p.id()))return;touched=System.currentTimeMillis();
        switch(p.operation()){
            case "s_ack"->{if(upload!=null&&p.value()>=0&&p.value()<upload.length){status="Отправка · "+p.value()*100/upload.length+"%";chunk(p.value());}}
            case "s_sent"->{upload=null;phase="sent";status="Кружок отправлен";}
            case "s_error"->{upload=null;download=null;phase="failed";status=p.target();}
            case "s_data"->{if(!phase.equals("download")||download==null)return;try{int size=Integer.parseInt(p.target());if(size<1||size>PhoneRoundData.MAX_SIZE||p.value()!=download.size()||p.bytes().length<1||download.size()+p.bytes().length>size||(downloadSize!=0&&downloadSize!=size))throw new IOException();downloadSize=size;download.writeBytes(p.bytes());status="Загрузка кружка · "+download.size()*100/size+"%";packet("next","",download.size(),new byte[0]);if(download.size()==size){media=PhoneRoundData.decode(download.toByteArray());download=null;phase="view";image=media.video().getFirst().bytes();play();}}catch(Exception e){phase="failed";status="Не удалось открыть кружок";download=null;packet("cancel","",0,new byte[0]);}}
        }
    }
    static void tick(){
        String transferLabel=PhoneClient.comms.state.transfer();
        if(transferLabel!=null&&transferLabel.contains("кружка")&&(phase.equals("upload")||phase.equals("download")))touched=System.currentTimeMillis();
        if(recording){if(failure!=null){String error=failure;finish();status=error;failure=null;}else if(elapsed()>=30000)finish();else if(elapsed()>7000&&image==null){finish();status="Камера не передаёт изображение. Проверьте Webcam";}}
        if(failure!=null&&!recording){status=failure;failure=null;stop();}
        if(playing!=0&&media!=null){int time=(int)((System.nanoTime()-playing)/1_000_000);if(time>media.duration()){stop();status="Воспроизведение завершено";}else{for(int i=media.video().size()-1;i>=0;i--)if(media.video().get(i).millis()<=time){image=media.video().get(i).bytes();break;}}}
        if((phase.equals("upload")||phase.equals("download"))&&System.currentTimeMillis()-touched>90000){packet("cancel","",0,new byte[0]);phase="failed";status="Время загрузки истекло";upload=null;download=null;}
    }
    static void reset(){
        recording=false;PhoneClient.capture=false;if(camera!=null){camera.close();camera=null;}
        if(FabricLoader.getInstance().isModLoaded("voicechat")){PhoneRoundSound.end();stop();}
        if(transfer!=null&&ClientPlayNetworking.canSend(PhonePayload.Round.UP))packet("cancel","",0,new byte[0]);transfer=null;upload=null;download=null;downloadSize=0;
        synchronized(video){video.clear();}synchronized(audio){audio.clear();}total=0;media=null;image=null;playing=0;failure=null;phase="idle";status="";PhoneRoundView.clear();
    }
    private PhoneRoundClient(){}
}
