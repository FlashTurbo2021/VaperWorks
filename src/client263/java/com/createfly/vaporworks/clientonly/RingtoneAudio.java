package com.createfly.vaporworks.clientonly;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** The same ringtone as Minecraft plays, in Voice Chat's 48 kHz mono format. */
public final class RingtoneAudio {
    private static final short[][] TONES=new short[3][];
    private static short[] active;
    private static javax.sound.sampled.Clip customClip;
    private static String cachedPath="";
    private static short[] customSamples;
    private static final javax.sound.sampled.AudioFormat FORMAT=new javax.sound.sampled.AudioFormat(48000,16,1,true,false);
    public static void importFile(java.nio.file.Path source,java.nio.file.Path destination)throws Exception{
        if(java.nio.file.Files.size(source)>8_000_000)throw new IllegalArgumentException("Максимум 8 МБ");
        byte[] pcm;
        if(source.toString().toLowerCase(java.util.Locale.ROOT).endsWith(".mp3"))pcm=BoomboxAudio.decodeMp3(source);
        else try(var input=javax.sound.sampled.AudioSystem.getAudioInputStream(source.toFile());var converted=javax.sound.sampled.AudioSystem.getAudioInputStream(FORMAT,input)){pcm=converted.readNBytes(2_880_002);}
        if(pcm.length<2||pcm.length>2_880_000)throw new IllegalArgumentException("Рингтон должен длиться от 1 сэмпла до 30 секунд");
        var data=new short[pcm.length/2];ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(data);
        int peak=1;for(short sample:data)peak=Math.max(peak,Math.abs((int)sample));
        float gain=Math.min(1f,16000f/peak);ByteBuffer out=ByteBuffer.allocate(data.length*2).order(ByteOrder.LITTLE_ENDIAN);for(short sample:data)out.putShort((short)(sample*gain));
        java.nio.file.Files.createDirectories(destination.getParent());var temp=java.nio.file.Files.createTempFile(destination.getParent(),"ring-",".tmp");
        try{java.nio.file.Files.write(temp,out.array());java.nio.file.Files.move(temp,destination,java.nio.file.StandardCopyOption.REPLACE_EXISTING);}finally{java.nio.file.Files.deleteIfExists(temp);}
        synchronized(RingtoneAudio.class){cachedPath="";customSamples=null;}
    }
    public static synchronized long custom(String path,boolean voice)throws Exception{
        if(!cachedPath.equals(path)||customSamples==null){byte[] bytes=java.nio.file.Files.readAllBytes(java.nio.file.Path.of(path));if(bytes.length<2||bytes.length>2_880_000)throw new IOException("Invalid ringtone");customSamples=new short[bytes.length/2];ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(customSamples);cachedPath=path;}
        stop();var bytes=ByteBuffer.allocate(customSamples.length*2).order(ByteOrder.LITTLE_ENDIAN);for(short sample:customSamples)bytes.putShort(sample);
        try{customClip=javax.sound.sampled.AudioSystem.getClip();customClip.open(FORMAT,bytes.array(),0,bytes.capacity());customClip.start();}catch(javax.sound.sampled.LineUnavailableException|IllegalArgumentException e){if(customClip!=null){customClip.close();customClip=null;}}
        if(voice){active=customSamples;started=System.nanoTime();position=0;}
        return Math.max(1000,customSamples.length/48+1000);
    }
    private static long started;
    private static int position;
    public static synchronized void start(int variant){
        stop();int index=Math.floorMod(variant,3);
        if(TONES[index]==null){
            try(var in=RingtoneAudio.class.getResourceAsStream("/assets/vaporworks/ringtones/"+index+".pcm")){
                if(in==null)throw new IOException("Missing ringtone "+index);
                byte[] bytes=in.readAllBytes();short[] samples=new short[bytes.length/2];
                ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples);TONES[index]=samples;
            }catch(IOException e){throw new IllegalStateException("Cannot load ringtone",e);}
        }
        active=TONES[index];started=System.nanoTime();position=0;
    }
    public static synchronized void stop(){active=null;if(customClip!=null){customClip.stop();customClip.close();customClip=null;}}
    public static synchronized short[] frame(){return frameAt(System.nanoTime());}
    static synchronized short[] frameAt(long now){
        if(active==null)return null;
        // Voice Chat consumes one 20 ms packet per callback. Wall-clock jitter must
        // never skip/repeat samples at the boundary between encoded packets.
        if(now-started>1_000_000_000L+active.length*1_000_000_000L/48000)return null;
        if(position>=active.length)return null;
        short[] frame=new short[960];System.arraycopy(active,position,frame,0,Math.min(frame.length,active.length-position));position+=frame.length;return frame;
    }
    private RingtoneAudio(){}
}
