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
    public static volatile float volume=.4f;
    public static volatile String status="Выбери WAV или MP3",title="";
    private static long startNanos;private static int offset;
    private static long loadGeneration;
    public static void load(Path path){
        stop();final long generation=++loadGeneration;status="Загрузка…";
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
                synchronized(BoomboxAudio.class){if(generation!=loadGeneration){if(local!=null)local.close();return;}samples=data;clip=local;offset=0;title=path.getFileName().toString();status="Готово";}
            }catch(Exception|LinkageError e){if(generation==loadGeneration)status="Не удалось открыть: "+e.getMessage();}
        });
    }
    private static byte[] decodeMp3(Path path)throws Exception{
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
    public static synchronized void toggle(){if(samples==null)return;if(playing){offset=position();playing=false;if(clip!=null)clip.stop();status="Пауза";}else{if(offset>=samples.length)offset=0;startNanos=System.nanoTime();playing=true;if(clip!=null){applyVolume();clip.setFramePosition(offset);clip.start();}status="Воспроизведение";}}
    public static synchronized void stopIfLoaded(){if(samples!=null||playing||clip!=null)stop();}
    public static synchronized void stop(){playing=false;offset=0;samples=null;if(clip!=null){clip.stop();clip.close();clip=null;}loadGeneration++;status="Остановлено";}
    public static synchronized void volume(float v){volume=Math.clamp(v,0,1);applyVolume();}
    private static void applyVolume(){if(clip!=null&&clip.isControlSupported(FloatControl.Type.MASTER_GAIN)){var control=(FloatControl)clip.getControl(FloatControl.Type.MASTER_GAIN);control.setValue(Math.clamp((float)(20*Math.log10(Math.max(.0001,volume))),control.getMinimum(),control.getMaximum()));}}
    private static int position(){return offset+(playing?(int)Math.min(Integer.MAX_VALUE,(System.nanoTime()-startNanos)*48000d/1_000_000_000):0);}
    public static synchronized short[] frame(){
        if(!playing||samples==null)return null;int pos=position();if(pos>=samples.length){playing=false;status="Конец записи";return null;}
        short[] frame=new short[960];for(int i=0;i<frame.length&&pos+i<samples.length;i++)frame[i]=(short)(samples[pos+i]*volume);return frame;
    }
    public static String time(){int seconds=position()/48000;return String.format("%d:%02d",seconds/60,seconds%60);}
    private BoomboxAudio(){}
}
