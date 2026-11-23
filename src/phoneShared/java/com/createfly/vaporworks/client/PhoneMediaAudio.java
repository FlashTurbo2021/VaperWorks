package com.createfly.vaporworks.client;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.TargetDataLine;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import org.lwjgl.openal.ALC11;
import org.lwjgl.system.MemoryStack;
import static org.lwjgl.openal.AL10.AL_FORMAT_MONO16;

final class PhoneMediaAudio {
    private static final int RATE = 8_000;

    static final class Recording implements AutoCloseable {
        final CompletableFuture<Void> started = new CompletableFuture<>();
        final CompletableFuture<byte[]> result = new CompletableFuture<>();
        private volatile boolean stop;

        Recording(int seconds) {
            Thread.ofPlatform().name("VaporWorks microphone").daemon().start(() -> record(seconds*RATE));
        }

        private void record(int limit) {
            try (Microphone microphone = openMicrophone()) {
                int rate = microphone.rate();
                microphone.start();
                var audio = new ByteArrayOutputStream(limit);
                byte[] pcm = new byte[rate/50*2];
                int phase=0, total=0, count=0;
                while (!stop && audio.size()<limit) {
                    int read=microphone.read(pcm);
                    if(read<=0)break;
                    started.complete(null);
                    for(int i=0;i+1<read&&audio.size()<limit;i+=2){
                        total+=(short)((pcm[i]&255)|(pcm[i+1]<<8));
                        count++;
                        phase+=RATE;
                        if(phase>=rate){
                            phase-=rate;
                            audio.write(encode(total/count));
                            total=count=0;
                        }
                    }
                }
                if(audio.size()<RATE/10)throw new IOException("Слишком короткая запись");
                result.complete(audio.toByteArray());
            } catch (IOException | RuntimeException failure) {
                started.completeExceptionally(failure);
                result.completeExceptionally(failure);
            }
        }

        @Override public void close() {stop=true;}
    }

    private interface Microphone extends AutoCloseable {
        int rate();
        void start();
        int read(byte[] pcm) throws IOException;
        @Override void close();
    }

    private record JavaMicrophone(TargetDataLine line, int rate) implements Microphone {
        public void start() {line.start();}
        public int read(byte[] pcm) {return line.read(pcm,0,pcm.length);}
        public void close() {line.close();}
    }

    private record OpenAlMicrophone(long device, int rate) implements Microphone {
        public void start() {ALC11.alcCaptureStart(device);}
        public int read(byte[] pcm) throws IOException {
            int samples=pcm.length/2;
            long deadline=System.nanoTime()+1_000_000_000L;
            while(ALC11.alcGetInteger(device,ALC11.ALC_CAPTURE_SAMPLES)<samples){
                if(System.nanoTime()>deadline)throw new IOException("Микрофон не передаёт звук");
                try{Thread.sleep(5);}catch(InterruptedException failure){
                    Thread.currentThread().interrupt();
                    throw new IOException("Запись прервана",failure);
                }
            }
            try(var stack=MemoryStack.stackPush()){
                var buffer=stack.mallocShort(samples);
                ALC11.alcCaptureSamples(device,buffer,samples);
                for(int i=0;i<samples;i++){
                    short sample=buffer.get(i);
                    pcm[2*i]=(byte)sample;
                    pcm[2*i+1]=(byte)(sample>>>8);
                }
            }
            return pcm.length;
        }
        public void close(){
            ALC11.alcCaptureStop(device);
            ALC11.alcCaptureCloseDevice(device);
        }
    }

    private record DesktopMicrophone(Process process) implements Microphone {
        public int rate() {return 48_000;}
        public void start() {}
        public int read(byte[] pcm) throws IOException {
            var stream=process.getInputStream();
            long deadline=System.nanoTime()+2_000_000_000L;
            while(stream.available()<pcm.length){
                if(!process.isAlive()||System.nanoTime()>deadline)
                    throw new IOException("Микрофон недоступен");
                try{Thread.sleep(5);}catch(InterruptedException failure){
                    Thread.currentThread().interrupt();
                    throw new IOException("Запись прервана",failure);
                }
            }
            return stream.readNBytes(pcm,0,pcm.length);
        }
        public void close(){process.destroyForcibly();}
    }

    private static Microphone openMicrophone() throws IOException {
        // On Linux OpenAL can use the desktop's PulseAudio or PipeWire source,
        // even when Java Sound only exposes raw ALSA devices.
        boolean linux=System.getProperty("os.name","").startsWith("Linux");
        if(linux){
            Microphone desktopSource=openDesktopMicrophone();
            if(desktopSource!=null)return desktopSource;
            Microphone nativeSource=openOpenAlMicrophone();
            if(nativeSource!=null)return nativeSource;
        }
        for(int rate:new int[]{48_000,44_100,16_000,8_000}){
            var format=new AudioFormat(rate,16,1,true,false);
            TargetDataLine line=null;
            try {
                line=(TargetDataLine)AudioSystem.getLine(new DataLine.Info(TargetDataLine.class,format));
                line.open(format,rate/5);
                return new JavaMicrophone(line,rate);
            } catch(LineUnavailableException|IllegalArgumentException failure) {
                if(line!=null)line.close();
            }
        }
        if(!linux){
            Microphone nativeSource=openOpenAlMicrophone();
            if(nativeSource!=null)return nativeSource;
        }
        throw new IOException("Микрофон недоступен");
    }

    private static Microphone openDesktopMicrophone(){
        String[][] commands={
            {"parec","--raw","--rate=48000","--channels=1","--format=s16le","--latency-msec=35","--client-name=VaperWorks"},
            {"pw-record","--raw","--rate","48000","--channels","1","--format","s16","--latency","35ms","-"}
        };
        for(String[] command:commands){
            Process process=null;
            try{
                process=new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD).start();
                var microphone=new DesktopMicrophone(process);
                // Only keep a backend that can deliver its first block.
                microphone.read(new byte[1920]);
                return microphone;
            }catch(IOException|SecurityException failure){
                if(process!=null)process.destroyForcibly();
            }
        }
        return null;
    }

    private static Microphone openOpenAlMicrophone(){
        try{
            for(int rate:new int[]{48_000,44_100}){
                long device=ALC11.alcCaptureOpenDevice((java.nio.ByteBuffer)null,rate,AL_FORMAT_MONO16,rate/2);
                if(device!=0)return new OpenAlMicrophone(device,rate);
            }
        }catch(LinkageError|RuntimeException ignored){
            // Java Sound remains available if the native library cannot load.
        }
        return null;
    }

    interface Playback extends AutoCloseable {
        boolean isRunning();
        long getMicrosecondPosition();
        @Override void close();
    }

    private record JavaPlayback(Clip clip) implements Playback {
        public boolean isRunning(){return clip.isRunning();}
        public long getMicrosecondPosition(){return clip.getMicrosecondPosition();}
        public void close(){clip.close();}
    }

    private record DesktopPlayback(Process process,long started) implements Playback {
        public boolean isRunning(){return process.isAlive();}
        public long getMicrosecondPosition(){return (System.nanoTime()-started)/1000;}
        public void close(){process.destroyForcibly();}
    }

    static Playback play(byte[] audio) throws LineUnavailableException {
        if(System.getProperty("os.name","").startsWith("Linux")){
            Playback desktop=playDesktop(audio);
            if(desktop!=null)return desktop;
        }
        LineUnavailableException last=new LineUnavailableException("Звук недоступен");
        for(int rate:new int[]{48_000,44_100,RATE}){
            var format=new AudioFormat(rate,16,1,true,false);
            int frames=audio.length*rate/RATE;
            byte[] pcm=new byte[frames*2];
            for(int i=0;i<frames;i++){
                int sample=decode(audio[i*RATE/rate]);
                pcm[2*i]=(byte)sample;
                pcm[2*i+1]=(byte)(sample>>>8);
            }
            Clip clip=null;
            try{
                clip=(Clip)AudioSystem.getLine(new DataLine.Info(Clip.class,format));
                clip.open(format,pcm,0,pcm.length);
                clip.start();
                return new JavaPlayback(clip);
            }catch(LineUnavailableException failure){
                if(clip!=null)clip.close();
                last=failure;
            }catch(IllegalArgumentException failure){
                if(clip!=null)clip.close();
                last.addSuppressed(failure);
            }
        }
        throw last;
    }

    private static Playback playDesktop(byte[] audio){
        String[][] commands={
            {"pacat","--playback","--raw","--rate=8000","--channels=1","--format=s16le","--latency-msec=35","--client-name=VaperWorks"},
            {"pw-play","--raw","--rate","8000","--channels","1","--format","s16","--latency","35ms","-"}
        };
        for(String[] command:commands){
            try{
                Process process=new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD).start();
                Thread.ofPlatform().name("VaperWorks voice playback").daemon().start(()->{
                    try(var input=process.getOutputStream()){
                        byte[] pcm=new byte[audio.length*2];
                        for(int i=0;i<audio.length;i++){
                            int sample=decode(audio[i]);
                            pcm[2*i]=(byte)sample;
                            pcm[2*i+1]=(byte)(sample>>>8);
                        }
                        input.write(pcm);
                    }catch(IOException ignored){
                        // Closing the phone stops playback and closes the pipe.
                    }
                });
                return new DesktopPlayback(process,System.nanoTime());
            }catch(IOException|SecurityException ignored){
                // Try the next desktop player.
            }
        }
        return null;
    }

    // G.711 μ-law maps a 16-bit sample to one byte while retaining quiet speech.
    static int encode(int sample) {
        int sign=sample<0?0x80:0;
        int magnitude=Math.min(Math.abs(sample),32635)+132;
        int exponent=Math.max(0,24-Integer.numberOfLeadingZeros(magnitude));
        int fraction=(magnitude>>(exponent+3))&15;
        return ~(sign|(exponent<<4)|fraction)&255;
    }

    static int decode(byte encoded) {
        int value=~encoded&255;
        int sample=(((value&15)*8+132)<<((value>>4)&7))-132;
        return (value&128)==0?sample:-sample;
    }

    private PhoneMediaAudio() {}
}
