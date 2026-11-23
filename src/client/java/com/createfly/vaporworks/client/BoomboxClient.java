package com.createfly.vaporworks.client;
import com.createfly.vaporworks.*;
import com.createfly.vaporworks.client.mixin.*;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.*;
import java.util.*;
public final class BoomboxClient {
 private static final class State {BoomboxService.View view;long seen;Speaker sound;}
 private static final Map<String,State> states=new HashMap<>();
 public static BoomboxService.View view(String id){var s=states.get(id);return s==null?null:s.view;}
 public static BoomboxService.View own(){var c=Minecraft.getInstance();if(c.player==null)return null;
  var inventory=c.player.getInventory();var held=c.player.getMainHandItem();if(!held.is(Vaporworks.BOOMBOX))held=c.player.getOffhandItem();
  if(held.is(Vaporworks.BOOMBOX)){var v=view(BoomboxItem.data(held).getStringOr("boombox_id",""));if(v!=null)return v;}
  for(int i=0;i<inventory.getContainerSize();i++){var box=inventory.getItem(i);if(box.is(Vaporworks.BOOMBOX)){var v=view(BoomboxItem.data(box).getStringOr("boombox_id",""));if(v!=null)return v;}}
  return states.values().stream().filter(s->s.view.entity()==-1&&s.view.owner().equals(c.player.getUUID().toString())&&c.player.distanceToSqr(s.view.x(),s.view.y(),s.view.z())<=24*24).map(s->s.view).min(java.util.Comparator.comparingDouble(v->c.player.distanceToSqr(v.x(),v.y(),v.z()))).orElse(null);
 }
 public static float amplitude(String id){var s=states.get(id);var c=Minecraft.getInstance();if(s==null||!s.view.on()||s.view.paused()||s.view.volume()==0||c.level==null)return 0;
  float value=s.view.amplitude();if(s.sound!=null&&s.sound.getSound()!=null){double seconds=(s.view.elapsedTicks()+Math.min(5,c.level.getGameTime()-s.seen)+c.getDeltaTracker().getGameTimeDeltaPartialTick(false))/20.0;value=BoomboxEnvelope.sample(s.sound.getSound().getPath(),seconds)*s.view.volume()/100f;}return Math.clamp(value,0,1);
 }
 private static boolean visibleShoulder(State s,int id){if(s.view.entity()!=id||!s.view.shoulder())return false;var c=Minecraft.getInstance();if(c.player==null||id!=c.player.getId())return true;for(int i=0;i<c.player.getInventory().getContainerSize();i++){var b=c.player.getInventory().getItem(i);if(b.is(Vaporworks.BOOMBOX)&&BoomboxItem.data(b).getStringOr("boombox_id","").equals(s.view.id()))return true;}return false;}
 public static boolean shoulder(int id){return states.values().stream().anyMatch(s->visibleShoulder(s,id));}
 public static ItemStack shoulderStack(int id){for(var s:states.values())if(visibleShoulder(s,id)){var item=new ItemStack(Vaporworks.BOOMBOX);BoomboxItem.skin(item,s.view.skin());BoomboxItem.strapColor(item,s.view.strapColor());net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,item,t->t.putString("boombox_id",s.view.id()));return item;}return ItemStack.EMPTY;}
 public static void init(){
  PhoneNetwork.receive(BoomboxPayload.TYPE,(p,ctx)->ctx.client().execute(()->receive(p)));
  ClientPlayConnectionEvents.DISCONNECT.register((handler,client)->clear());
  ClientTickEvents.END_CLIENT_TICK.register(c->{if(c.level==null){clear();return;}states.entrySet().removeIf(e->{var s=e.getValue();boolean expired=c.level.getGameTime()-s.seen>25;if(expired&&s.sound!=null)c.getSoundManager().stop(s.sound);return expired;});});
 }
 private static void clear(){var c=Minecraft.getInstance();for(var s:states.values())if(s.sound!=null)c.getSoundManager().stop(s.sound);states.clear();}
 private static void receive(BoomboxPayload payload){
  var c=Minecraft.getInstance();if(c.level==null)return;BoomboxService.View p;try{p=PhoneData.JSON.fromJson(payload.json(),BoomboxService.View.class);}catch(Exception e){return;}
  var s=states.computeIfAbsent(p.id(),k->new State());var old=s.view;s.view=p;s.seen=c.level.getGameTime();
  if(s.sound!=null&&(old==null||old.serial()!=p.serial()||!old.sound().equals(p.sound())||!p.on())){c.getSoundManager().stop(s.sound);s.sound=null;}
  if(s.sound==null&&p.on()&&!p.sound().isEmpty()){var id=Identifier.tryParse(p.sound());if(id!=null){s.sound=new Speaker(p.id(),id);c.getSoundManager().play(s.sound);}}
 }
 private static final class Speaker extends AbstractTickableSoundInstance implements net.fabricmc.fabric.api.client.sound.v1.FabricSoundInstance {
  final String id;final int offsetTicks;boolean wasPaused,positioned;
  Speaker(String id,Identifier sound){super(SoundEvent.createVariableRangeEvent(sound),SoundSource.RECORDS,net.minecraft.util.RandomSource.create());this.id=id;var state=view(id);offsetTicks=state==null?0:state.elapsedTicks();looping=false;tick();}
  @Override public java.util.concurrent.CompletableFuture<net.minecraft.client.sounds.AudioStream> getAudioStream(net.minecraft.client.sounds.SoundBufferLibrary library,Identifier path,boolean loop){
   var future=library.getStream(path,loop);
   if(offsetTicks<=0)return future;
   return future.thenApply(stream->{
    try{
     var format=stream.getFormat();long remaining=(long)(offsetTicks/20.0*format.getFrameRate())*format.getFrameSize();
     while(remaining>0){var data=stream.read((int)Math.min(65536,remaining));int read=data.remaining();if(read==0)break;remaining-=read;}
     return stream;
    }catch(java.io.IOException e){try{stream.close();}catch(java.io.IOException ignored){}throw new java.util.concurrent.CompletionException(e);}
   });
  }
  public boolean canStartSilent(){return true;}
  public void tick(){var c=Minecraft.getInstance();var v=view(id);if(v==null||!v.on()||c.level==null){stop();return;}
   x=v.x();y=v.y();z=v.z();if(v.entity()>=0){var e=c.level.getEntity(v.entity());if(e!=null){x=e.getX();y=e.getY()+1.35;z=e.getZ();}}
   float target=v.volume()/100f;if(c.player!=null){var hit=c.level.clip(new net.minecraft.world.level.ClipContext(new Vec3(x,y,z),c.player.getEyePosition(),net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,c.player));if(hit.getType()!=HitResult.Type.MISS)target*=.28f;}
   volume+=(target-volume)*.25f;
   var engine=((BoomboxSoundManagerAccessor)c.getSoundManager()).vaporworks$engine();var handle=((BoomboxSoundEngineAccessor)engine).vaporworks$channels().get(this);
   if(handle!=null){if(!positioned&&getSound()!=null){positioned=true;if(offsetTicks>0&&!getSound().shouldStream())handle.execute(ch->org.lwjgl.openal.AL10.alSourcef(((BoomboxChannelAccessor)ch).vaporworks$source(),org.lwjgl.openal.AL11.AL_SEC_OFFSET,offsetTicks/20f));}boolean pause=v.paused(),resume=wasPaused;handle.execute(ch->{if(pause)ch.pause();else if(resume)ch.unpause();});wasPaused=pause;}
  }
 }
 private BoomboxClient(){}
}
