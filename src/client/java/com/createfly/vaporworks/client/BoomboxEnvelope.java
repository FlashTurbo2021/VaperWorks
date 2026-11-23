package com.createfly.vaporworks.client;
import java.util.*;
import java.util.concurrent.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.resources.Identifier;
/** Small 50 ms RMS envelopes, decoded once off the render thread from the actual record. */
final class BoomboxEnvelope {
 private static final Map<Identifier,CompletableFuture<float[]>> cache=new ConcurrentHashMap<>();
 static float sample(Identifier path,double seconds){
  var future=cache.computeIfAbsent(path,p->CompletableFuture.supplyAsync(()->decode(p)));
  float[] data=future.getNow(null);if(data==null||data.length==0)return 0;
  double position=Math.max(0,seconds*20);int i=(int)position;if(i>=data.length)return 0;
  return (float)(data[i]+(data[Math.min(i+1,data.length-1)]-data[i])*(position-i));
 }
 private static float[] decode(Identifier path){
  try(var stream=new JOrbisAudioStream(Minecraft.getInstance().getResourceManager().open(path))){
   int window=Math.max(1,(int)(stream.getFormat().getSampleRate()*stream.getFormat().getChannels()/20));
   var values=new ArrayList<Float>();double[] square={0};int[] count={0};
   it.unimi.dsi.fastutil.floats.FloatConsumer consumer=value->{square[0]+=value*value;if(++count[0]>=window){values.add((float)Math.min(1,Math.sqrt(square[0]/count[0])*3));square[0]=0;count[0]=0;}};
   while(values.size()<20*60*15&&stream.readChunk(consumer)){}
   if(count[0]>0)values.add((float)Math.min(1,Math.sqrt(square[0]/count[0])*3));
   float[] result=new float[values.size()];for(int i=0;i<result.length;i++)result[i]=values.get(i);return result;
  }catch(Exception ignored){return new float[0];}
 }
 private BoomboxEnvelope(){}
}
