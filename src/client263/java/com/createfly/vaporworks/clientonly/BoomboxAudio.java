package com.createfly.vaporworks.clientonly;

import javax.sound.sampled.*;
import java.nio.file.*;
import java.nio.*;
import java.util.concurrent.*;

/** Local files -> 48kHz mono PCM. Voice Chat carries frames as the player's positional audio. */
public final class BoomboxAudio {
    private static final AudioFormat FORMAT=new AudioFormat(48000,16,1,true,false);
    private static final ExecutorService DECODER=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"Vaporworks music");t.setDaemon(true);return t;});
    private static volatile short[] samples;
    private static volatile Clip clip;
    private static volatile boolean playing;
    private static volatile boolean available;
    public static volatile float volume=.4f;
    public static volatile String status="Выбери WAV или MP3",title="";
    private static long startNanos;private static int offset;
    private static long loadGeneration;
    private static int voicePosition=-1;
    private static Path selected;
    private static boolean restored;
    private static int repeat;
    private static long lastSave;
    private static Path state(){return RelayClient.DIR.resolve("music-player.properties");}
    static {Runtime.getRuntime().addShutdownHook(new Thread(BoomboxAudio::saveState,"VaperWorks music state"));}
    public static synchronized String repeatLabel(){return switch(repeat){case 1->"Повтор трека";case 2->"Список по кругу";default->"Без повтора";};}
    public static synchronized void cycleRepeat(){repeat=(repeat+1)%3;saveState();}
    private static synchronized void saveState(){
        if(!restored)return;
        try{Path STATE=state();var p=new java.util.Properties();p.setProperty("volume",Float.toString(volume));p.setProperty("repeat",Integer.toString(repeat));
            if(selected!=null){p.setProperty("file",selected.toString());p.setProperty("title",title);p.setProperty("position",Integer.toString(samples==null?offset:Math.min(position(),samples.length)));}
            Files.createDirectories(STATE.getParent());Path temp=Files.createTempFile(STATE.getParent(),"player-",".tmp");
            try{try(var out=Files.newOutputStream(temp)){p.store(out,"Music player");}Files.move(temp,STATE,StandardCopyOption.REPLACE_EXISTING);}finally{Files.deleteIfExists(temp);}
        }catch(Exception ignored){}
    }
    private static synchronized void restore(){
        restored=true;try{Path STATE=state();var p=new java.util.Properties();try(var in=Files.newInputStream(STATE)){p.load(in);}
            float v=Float.parseFloat(p.getProperty("volume","0.4"));volume=Float.isFinite(v)?Math.clamp(v,0,1):.4f;
            repeat=Math.clamp(Integer.parseInt(p.getProperty("repeat","0")),0,2);
            String file=p.getProperty("file","");if(!file.isBlank()&&Files.isRegularFile(Path.of(file)))load(Path.of(file),p.getProperty("title",""),false,Math.max(0,Integer.parseInt(p.getProperty("position","0"))));
        }catch(Exception ignored){}
    }
    public static synchronized double progress(){return samples==null?0:Math.clamp(position()/(double)samples.length,0,1);}
    public static synchronized String duration(){return clock(samples==null?0:samples.length/48000);}
    public static synchronized void seekFraction(double fraction){if(samples==null)return;offset=(int)(Math.clamp(fraction,0,1)*samples.length);startNanos=System.nanoTime();voicePosition=offset;if(clip!=null){clip.setFramePosition(offset);if(playing)clip.start();}saveState();}
    private static void finished(){
        playing=false;offset=samples==null?0:samples.length;if(clip!=null)clip.stop();
        if(repeat==1){offset=0;toggle();return;}
        if(repeat==2)try{var tracks=MusicLibrary.local().tracks();if(!tracks.isEmpty()){int current=-1;for(int i=0;i<tracks.size();i++)if(MusicLibrary.local().file(tracks.get(i)).toAbsolutePath().equals(selected))current=i;var next=tracks.get((current+1)%tracks.size());load(MusicLibrary.local().file(next),next.title());return;}}catch(Exception e){status="Не удалось открыть следующий трек";return;}
        status="Конец записи";saveState();
    }
    public static void load(Path path){load(path,path.getFileName().toString());}
    public static void load(Path path,String displayTitle){
        load(path,displayTitle,true,0);
    }
    private static synchronized void load(Path path,String displayTitle,boolean autoplay,int resume){
        stop();selected=path.toAbsolutePath();title=displayTitle;offset=resume;final long generation=++loadGeneration;status="Загрузка…";
        DECODER.execute(()->{
            try{
                if(Files.size(path)>80_000_000)throw new IllegalArgumentException("Файл больше 80 МБ");
                byte[] pcm;
                if(path.getFileName().toString().toLowerCase().endsWith(".mp3"))pcm=decodeMp3(path);
                else try(var input=AudioSystem.getAudioInputStream(path.toFile());var converted=AudioSystem.getAudioInputStream(FORMAT,input)){pcm=converted.readNBytes(57_600_002);}
                if(pcm.length>57_600_000)throw new IllegalArgumentException("Максимум 10 минут");
                if(pcm.length<2)throw new IllegalArgumentException("Пустая запись");
                short[] data=new short[pcm.length/2];ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(data);
                Clip local=null;try{local=AudioSystem.getClip();local.open(FORMAT,pcm,0,pcm.length-pcm.length%2);}catch(LineUnavailableException|IllegalArgumentException e){if(local!=null)local.close();local=null;}
                synchronized(BoomboxAudio.class){if(generation!=loadGeneration){if(local!=null)local.close();return;}samples=data;clip=local;offset=Math.min(resume,data.length);title=displayTitle;status="Пауза";if(autoplay)toggle();saveState();}
            }catch(Exception|LinkageError e){if(generation==loadGeneration)status="Не удалось открыть: "+e.getMessage();}
        });
    }
    public static void tick(net.minecraft.client.Minecraft mc){
        boolean found=false;
        if(mc.player!=null&&mc.level!=null){
            for(int slot=0;slot<mc.player.getInventory().getContainerSize();slot++){var stack=mc.player.getInventory().getItem(slot);var d=ClientMod.device(stack);if(d!=null&&d.model().kind().equals("boombox")){found=true;break;}}
            if(!found)for(var entity:mc.level.entitiesForRendering())if(entity instanceof net.minecraft.world.entity.decoration.ItemFrame f&&f.distanceToSqr(mc.player)<=36){var d=ClientMod.device(f.getItem());if(d!=null&&d.model().kind().equals("boombox")){found=true;break;}}
        }
        available=found;
        if(found&&!restored)restore();
        synchronized(BoomboxAudio.class){if(playing&&samples!=null&&position()>=samples.length)finished();}
        if(restored&&System.nanoTime()-lastSave>5_000_000_000L){lastSave=System.nanoTime();DECODER.execute(BoomboxAudio::saveState);}
        if(!found&&playing){synchronized(BoomboxAudio.class){offset=position();playing=false;if(clip!=null)clip.stop();status="Бумбокс недоступен · воспроизведение приостановлено";}}
    }
    public static boolean available(){return available;}
    public static synchronized boolean playing(){return playing&&samples!=null&&position()<samples.length;}
    public static synchronized boolean loaded(){return samples!=null;}
    public static synchronized int seconds(){return position()/48000;}
    public static synchronized float amplitude(){
        if(!playing()||volume==0)return 0;
        int pos=position(),end=Math.min(samples.length,pos+960);double sum=0;
        for(int i=pos;i<end;i++)sum+=(double)samples[i]*samples[i];
        return (float)Math.clamp(Math.sqrt(sum/Math.max(1,end-pos))/10000*volume,0,1);
    }
    public static byte[] decodeMp3(Path path)throws Exception{
        if(!net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("voicechat"))throw new IllegalArgumentException("Для MP3 нужен Simple Voice Chat");
        return Mp3.decode(path);
    }
    private static final class Mp3 {
        static byte[] decode(Path path)throws Exception{
            var api=VoiceBridge.api;if(api==null)throw new IllegalArgumentException("Simple Voice Chat ещё не готов");
            try(var in=Files.newInputStream(path)){
                var decoder=api.createMp3Decoder(in);short[] decoded=decoder.decode();AudioFormat source=decoder.getAudioFormat();
                ByteBuffer b=ByteBuffer.allocate(decoded.length*2).order(source.isBigEndian()?ByteOrder.BIG_ENDIAN:ByteOrder.LITTLE_ENDIAN);for(short s:decoded)b.putShort(s);
                try(var stream=new AudioInputStream(new java.io.ByteArrayInputStream(b.array()),source,decoded.length/source.getChannels());var converted=AudioSystem.getAudioInputStream(FORMAT,stream)){return converted.readNBytes(57_600_002);}
            }
        }
    }
    public static synchronized void toggle(){if(!available){status="Нужен бумбокс в инвентаре или рядом в рамке";return;}if(samples==null)return;if(playing){offset=position();playing=false;if(clip!=null)clip.stop();status="Пауза";}else{if(offset>=samples.length)offset=0;startNanos=System.nanoTime();voicePosition=offset;playing=true;if(clip!=null){applyVolume();clip.setFramePosition(offset);clip.start();}status="Воспроизведение";}}
    public static synchronized void stopIfLoaded(){if(samples!=null||playing||clip!=null){offset=Math.min(position(),samples.length);playing=false;saveState();if(clip!=null){clip.stop();clip.close();clip=null;}samples=null;loadGeneration++;restored=false;}}
    public static synchronized void stop(){playing=false;offset=0;voicePosition=-1;samples=null;if(clip!=null){clip.stop();clip.close();clip=null;}loadGeneration++;status="Остановлено";}
    public static synchronized void volume(float v){volume=Math.clamp(v,0,1);applyVolume();}
    private static void applyVolume(){if(clip!=null&&clip.isControlSupported(FloatControl.Type.MASTER_GAIN)){var control=(FloatControl)clip.getControl(FloatControl.Type.MASTER_GAIN);control.setValue(Math.clamp((float)(20*Math.log10(Math.max(.0001,volume))),control.getMinimum(),control.getMaximum()));}}
    private static int position(){return offset+(playing?(int)Math.min(Integer.MAX_VALUE,(System.nanoTime()-startNanos)*48000d/1_000_000_000):0);}
    public static synchronized short[] frame(){
        if(!playing||samples==null)return null;int pos=voicePosition<0?position():voicePosition;if(pos>=samples.length){return null;}
        short[] frame=new short[960];for(int i=0;i<frame.length&&pos+i<samples.length;i++)frame[i]=(short)(samples[pos+i]*volume);voicePosition=pos+frame.length;return frame;
    }
    public static synchronized void seek(int seconds){if(samples==null)return;offset=Math.clamp((long)position()+seconds*48000L,0,samples.length);startNanos=System.nanoTime();voicePosition=offset;if(clip!=null){clip.setFramePosition(offset);if(playing)clip.start();}}
    public static synchronized String time(){return clock(seconds());}
    private static String clock(int seconds){return String.format("%d:%02d",seconds/60,seconds%60);}
    private BoomboxAudio(){}
}
