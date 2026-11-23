package com.createfly.vaporworks.clientonly;

import java.util.Arrays;

final class RingtoneAudioTest {
    static void run()throws Exception{
        var clock=RingtoneAudio.class.getDeclaredField("started");clock.setAccessible(true);
        for(int variant=0;variant<3;variant++){
            RingtoneAudio.start(variant);long start=clock.getLong(null);
            long energy=0;int frames=0;
            for(long time=start;;time+=20_000_000){
                short[] frame=RingtoneAudio.frameAt(time);if(frame==null)break;
                if(frame.length!=960)throw new AssertionError("Voice Chat frame size");
                for(short sample:frame)energy+=(long)sample*sample;
                if(++frames>150)throw new AssertionError("Ringtone does not finish");
            }
            if(frames<40||energy<100_000_000L)throw new AssertionError("Silent/truncated ringtone "+variant);
            if(RingtoneAudio.frameAt(start+4_000_000_000L)!=null)throw new AssertionError("Gap between rings");
            RingtoneAudio.start(variant);long replay=clock.getLong(null);
            short[] first=RingtoneAudio.frameAt(replay);
            RingtoneAudio.start(variant);if(!Arrays.equals(first,RingtoneAudio.frameAt(clock.getLong(null))))throw new AssertionError("Replay changed tone");
            // Timing jitter must not change the PCM stream sent to the encoder.
            RingtoneAudio.start(variant);start=clock.getLong(null);
            var regular=new java.util.ArrayList<short[]>();
            for(int i=0;i<95;i++)regular.add(RingtoneAudio.frameAt(start+i*20_000_000L));
            RingtoneAudio.start(variant);start=clock.getLong(null);
            for(int i=0;i<95;i++){
                long jitter=(i%3-1)*7_000_000L;
                if(!Arrays.equals(regular.get(i),RingtoneAudio.frameAt(start+i*20_000_000L+jitter)))
                    throw new AssertionError("Packet jitter changed ringtone samples: "+variant+"/"+i);
            }
            RingtoneAudio.stop();if(RingtoneAudio.frame()!=null)throw new AssertionError("Ringtone continues after stop");
        }
        var directory=java.nio.file.Files.createTempDirectory("ringtone-test");
        try{
            var source=directory.resolve("custom.wav");var destination=directory.resolve("custom.pcm");
            byte[] pcm=new byte[96000];java.nio.ByteBuffer values=java.nio.ByteBuffer.wrap(pcm).order(java.nio.ByteOrder.LITTLE_ENDIAN);while(values.remaining()>=2)values.putShort((short)30000);
            var format=new javax.sound.sampled.AudioFormat(48000,16,1,true,false);
            try(var stream=new javax.sound.sampled.AudioInputStream(new java.io.ByteArrayInputStream(pcm),format,48000)){javax.sound.sampled.AudioSystem.write(stream,javax.sound.sampled.AudioFileFormat.Type.WAVE,source.toFile());}
            RingtoneAudio.importFile(source,destination);byte[] imported=java.nio.file.Files.readAllBytes(destination);
            if(imported.length!=pcm.length)throw new AssertionError("Custom ringtone duration changed");
            var samples=java.nio.ByteBuffer.wrap(imported).order(java.nio.ByteOrder.LITTLE_ENDIAN).asShortBuffer();while(samples.hasRemaining())if(Math.abs((int)samples.get())>16000)throw new AssertionError("Custom ringtone clips");
            java.nio.file.Files.write(source,new byte[8_000_001]);boolean rejected=false;try{RingtoneAudio.importFile(source,destination);}catch(IllegalArgumentException expected){rejected=true;}
            if(!rejected||!Arrays.equals(imported,java.nio.file.Files.readAllBytes(destination)))throw new AssertionError("Invalid import replaced saved ringtone");
        }finally{try(var paths=java.nio.file.Files.walk(directory)){for(var path:paths.sorted(java.util.Comparator.reverseOrder()).toList())java.nio.file.Files.deleteIfExists(path);}}
        System.out.println("Ringtone PCM: 3 variants, 48kHz/960-sample frames, audible energy, replay, end and cancellation passed");
    }
}
