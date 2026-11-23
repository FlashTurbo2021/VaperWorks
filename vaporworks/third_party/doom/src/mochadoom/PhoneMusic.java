/* SPDX-License-Identifier: GPL-3.0-or-later */
package mochadoom;
import javax.sound.midi.*;
import javax.sound.sampled.*;
import java.util.Map;
public final class PhoneMusic {
    /** Software MIDI synth -> PCM stream -> OpenAL, without an OS MIDI device. */
    public static Receiver receiver() throws Exception {
        Synthesizer synth=MidiSystem.getSynthesizer();
        Class<?> api=Class.forName("com.sun.media.sound.AudioSynthesizer");
        AudioFormat format=new AudioFormat(44100,16,2,true,false);
        AudioInputStream stream=(AudioInputStream)api.getMethod("openStream",AudioFormat.class,Map.class).invoke(synth,format,Map.of());
        PhoneAudioLine line=new PhoneAudioLine();line.open(format);line.start();
        Thread pump=new Thread(()->{try{byte[] pcm=new byte[4096];int n;while((n=stream.read(pcm))>0)line.write(pcm,0,n);}catch(Exception e){System.err.println("Doom MIDI stream stopped: "+e);}finally{line.close();synth.close();}},"Doom MIDI PCM");pump.setDaemon(true);pump.start();
        return synth.getReceiver();
    }
}
