package com.createfly.vaporworks.clientonly;
final class BoomboxAudioTest {
 static void run()throws Exception{
  var samples=BoomboxAudio.class.getDeclaredField("samples");samples.setAccessible(true);
  var playing=BoomboxAudio.class.getDeclaredField("playing");playing.setAccessible(true);
  var cursor=BoomboxAudio.class.getDeclaredField("voicePosition");cursor.setAccessible(true);
  short[] pcm=new short[4800];for(int i=0;i<pcm.length;i++)pcm[i]=(short)i;
  samples.set(null,pcm);playing.setBoolean(null,true);cursor.setInt(null,0);float old=BoomboxAudio.volume;BoomboxAudio.volume=1;
  try{for(int f=0;f<5;f++){Thread.sleep(f%2==0?1:30);var frame=BoomboxAudio.frame();for(int i=0;i<960;i++)if(frame[i]!=pcm[f*960+i])throw new AssertionError("Audio repeats/skips under callback jitter");}
   if(BoomboxAudio.frame()!=null)throw new AssertionError("Stream must end");
   playing.setBoolean(null,false);BoomboxAudio.seekFraction(.5);
   if(cursor.getInt(null)!=2400||Math.abs(BoomboxAudio.progress()-.5)>.001)throw new AssertionError("Seek must align local and voice cursors");
   var available=BoomboxAudio.class.getDeclaredField("available");available.setAccessible(true);available.setBoolean(null,true);
   BoomboxAudio.cycleRepeat();var finish=BoomboxAudio.class.getDeclaredMethod("finished");finish.setAccessible(true);finish.invoke(null);
   if(!playing.getBoolean(null)||cursor.getInt(null)!=0)throw new AssertionError("Repeat must restart voice stream");
   BoomboxAudio.cycleRepeat();BoomboxAudio.cycleRepeat();available.setBoolean(null,false);
  }finally{BoomboxAudio.volume=old;BoomboxAudio.stop();}
 }
}
