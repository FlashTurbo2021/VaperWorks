/* SPDX-License-Identifier: GPL-3.0-or-later */
package mochadoom;
import javax.sound.sampled.*;
import java.nio.*;
import java.util.*;
import java.util.concurrent.*;
import org.lwjgl.openal.*;
import static org.lwjgl.openal.AL10.*;
import static org.lwjgl.openal.ALC10.*;

/** Java Sound compatible PCM sink backed by the game's existing OpenAL runtime. */
public final class PhoneAudioLine implements SourceDataLine {
    private AudioFormat format;private volatile boolean open,running;private long written;
    private final BlockingQueue<byte[]> queue=new ArrayBlockingQueue<>(4);
    public void open(AudioFormat f,int size)throws LineUnavailableException {format=f;open=true;Thread t=new Thread(this::play,"Doom OpenAL PCM");t.setDaemon(true);t.start();}
    public void open(AudioFormat f)throws LineUnavailableException{open(f,16384);}
    private void play(){
        long device=0,context=0;
        try{
            device=alcOpenDevice((ByteBuffer)null);if(device==0)throw new IllegalStateException("No OpenAL device");
            ALCCapabilities caps=ALC.createCapabilities(device);context=alcCreateContext(device,(IntBuffer)null);
            if(caps.ALC_EXT_thread_local_context)EXTThreadLocalContext.alcSetThreadContext(context);else alcMakeContextCurrent(context);
            AL.createCapabilities(caps);int source=alGenSources();alSourcef(source,AL_GAIN,.65f);
            Set<Integer> buffers=new HashSet<>();int queued=0;boolean reported=false;
            while(open){
                int done=alGetSourcei(source,AL_BUFFERS_PROCESSED);
                while(done-->0){int b=alSourceUnqueueBuffers(source);alDeleteBuffers(b);buffers.remove(b);queued--;}
                if(queued>=4){Thread.sleep(4);continue;}
                byte[] data=queue.poll(10,TimeUnit.MILLISECONDS);if(data==null)continue;
                ByteBuffer pcm=ByteBuffer.allocateDirect(data.length).order(ByteOrder.nativeOrder());
                if(format.isBigEndian())for(int i=0;i+1<data.length;i+=2)pcm.putShort((short)((data[i]&255)<<8|(data[i+1]&255)));
                else pcm.put(data);
                pcm.flip();int buffer=alGenBuffers();buffers.add(buffer);alBufferData(buffer,format.getChannels()==2?AL_FORMAT_STEREO16:AL_FORMAT_MONO16,pcm,(int)format.getSampleRate());alSourceQueueBuffers(source,buffer);queued++;
                if(alGetSourcei(source,AL_SOURCE_STATE)!=AL_PLAYING)alSourcePlay(source);
                if(!reported){boolean audible=false;for(byte sample:data)if(sample!=0){audible=true;break;}if(audible&&alGetSourcei(source,AL_SOURCE_STATE)==AL_PLAYING&&alGetError()==AL_NO_ERROR){System.out.println("DOOM_AUDIO_PLAYING="+(int)format.getSampleRate()+"Hz "+format.getChannels()+"ch");reported=true;}}
            }
            alSourceStop(source);alDeleteSources(source);for(int b:buffers)alDeleteBuffers(b);
        }catch(Throwable e){System.err.println("Doom PCM output unavailable: "+e);}
        finally{open=false;queue.clear();if(context!=0){alcMakeContextCurrent(0);alcDestroyContext(context);}if(device!=0)alcCloseDevice(device);}
    }
    public int write(byte[] b,int off,int len){if(!open){try{Thread.sleep(Math.max(1,(long)(len*1000.0/format.getFrameSize()/format.getSampleRate())));}catch(InterruptedException e){Thread.currentThread().interrupt();}return len;}try{byte[] copy=Arrays.copyOfRange(b,off,off+len);while(open&&!queue.offer(copy,100,TimeUnit.MILLISECONDS)){}written+=len;}catch(InterruptedException e){Thread.currentThread().interrupt();}return len;}
    public void drain(){while(open&&!queue.isEmpty())try{Thread.sleep(10);}catch(InterruptedException e){break;}}
    public void flush(){queue.clear();}public void start(){running=true;}public void stop(){running=false;}public boolean isRunning(){return running;}public boolean isActive(){return running&&open;}
    public AudioFormat getFormat(){return format;}public int getBufferSize(){return 16384;}public int available(){return queue.remainingCapacity()*4096;}public int getFramePosition(){return (int)getLongFramePosition();}public long getLongFramePosition(){return format==null?0:written/format.getFrameSize();}public long getMicrosecondPosition(){return format==null?0:(long)(getLongFramePosition()*1000000/format.getSampleRate());}public float getLevel(){return 0;}
    public Line.Info getLineInfo(){return new DataLine.Info(SourceDataLine.class,format);}public void open(){}public void close(){open=false;queue.clear();}public boolean isOpen(){return open;}public Control[] getControls(){return new Control[0];}public boolean isControlSupported(Control.Type type){return false;}public Control getControl(Control.Type type){throw new IllegalArgumentException();}public void addLineListener(LineListener l){}public void removeLineListener(LineListener l){}
}
