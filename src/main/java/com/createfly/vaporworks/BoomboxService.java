package com.createfly.vaporworks;

import java.util.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.server.level.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/** Playback belongs to a physical stack, whether in an inventory or in a placed speaker. */
public final class BoomboxService {
 private static final Map<String,Session> sessions=new HashMap<>();
 private static final Set<BoomboxBlockEntity> placed=Collections.newSetFromMap(new IdentityHashMap<>());
 private static int sequence;
 private static final class Session {
  Object audio;String sound="";int serial=++sequence,duration;ItemStack box;ServerLevel level;
  Session(ItemStack b,ServerLevel l){box=b;level=l;}
 }
 public record View(String id,int entity,boolean shoulder,double x,double y,double z,String sound,int serial,boolean on,boolean paused,int seconds,int battery,int volume,String title,String skin,String owner,long buttonUntil,String button,int elapsedTicks,float amplitude,int strapColor,int track,List<String> playlist){}
 public static void init(){
  BoomboxContent.init();
  DiscLyricsServer.init();
  PayloadTypeRegistry.clientboundPlay().register(BoomboxPayload.TYPE,BoomboxPayload.CODEC);
  ServerTickEvents.END_SERVER_TICK.register(server->{
   placed.removeIf(b->b.isRemoved()||b.getLevel()==null);
   Set<String> present=new HashSet<>();
   for(var p:server.getPlayerList().getPlayers()){
    var boxes=carried(p);boolean shoulder=!p.getMainHandItem().is(Vaporworks.BOOMBOX)&&!p.getOffhandItem().is(Vaporworks.BOOMBOX);boolean shown=false;
    for(var b:boxes){String id=BoomboxItem.id(b);if(present.contains(id)){CustomData.update(DataComponents.CUSTOM_DATA,b,t->t.remove("boombox_id"));id=BoomboxItem.id(b);}present.add(id);if(BoomboxItem.data(b).getStringOr("boombox_owner","").isEmpty())BoomboxItem.owner(b,p);
     advance(b,(ServerLevel)p.level(),p.position().add(0,1.35,0),p);
     if(p.tickCount%5==0)sync(b,(ServerLevel)p.level(),p.position().add(0,1.35,0),p.getId(),shoulder&&!shown,p);shown=true;
    }
   }
   for(var b:placed)if(!b.box.isEmpty())present.add(BoomboxItem.id(b.box));
   for(var id:new ArrayList<>(sessions.keySet()))if(!present.contains(id))close(id);
  });
  ServerPlayConnectionEvents.DISCONNECT.register((h,s)->stop(h.player));
  ServerLifecycleEvents.SERVER_STOPPING.register(server->{for(var id:new ArrayList<>(sessions.keySet()))close(id);placed.clear();});
 }
 public static List<ItemStack> carried(ServerPlayer p){var list=new ArrayList<ItemStack>();for(int i=0;i<p.getInventory().getContainerSize();i++){var b=p.getInventory().getItem(i);if(b.is(Vaporworks.BOOMBOX))list.add(b);}if(p.getOffhandItem().is(Vaporworks.BOOMBOX)&&list.stream().noneMatch(b->b==p.getOffhandItem()))list.add(p.getOffhandItem());return list;}
 public static void tickPlaced(BoomboxBlockEntity b){
  if(!(b.getLevel() instanceof ServerLevel l))return;placed.add(b);var pos=Vec3.atCenterOf(b.getBlockPos());advance(b.box,l,pos,null);if(l.getGameTime()%5==0)sync(b.box,l,pos,-1,false,null);
 }
 private static void advance(ItemStack b,ServerLevel l,Vec3 pos,ServerPlayer carrier){
  String id=BoomboxItem.id(b);var tag=BoomboxItem.data(b);
  if(tag.getLongOr("boombox_button_until",0)>0&&tag.getLongOr("boombox_button_until",0)<=l.getGameTime()){CustomData.update(DataComponents.CUSTOM_DATA,b,t->t.remove("boombox_button_until"));BoomboxItem.model(b,false);}
  long energy=((BoomboxItem)b.getItem()).getStoredEnergy(b);
  if(!BoomboxItem.playing(b)||energy<BoomboxItem.DRAIN||BoomboxItem.disc(b).isEmpty()||carrier!=null&&!carrier.isAlive()){
   close(id);if(energy<BoomboxItem.DRAIN)BoomboxItem.playing(b,false);return;
  }
  Session s=sessions.get(id);
  if(s!=null&&(s.level!=l||s.box!=b)){close(id);s=null;}
  if(s==null&&!BoomboxItem.paused(b)){
   s=new Session(b,l);try{
    var disc=BoomboxItem.disc(b);Class<?> bridge=null;try{bridge=Class.forName("space.subkek.customdiscs.fabric.PortablePlayback");}catch(ClassNotFoundException ignored){}
    if(bridge!=null&&(boolean)bridge.getMethod("isCustom",ItemStack.class).invoke(null,disc)){
     s.audio=bridge.getMethod("startAt",ServerLevel.class,ItemStack.class,double.class,double.class,double.class,int.class,int.class).invoke(null,l,disc,pos.x,pos.y,pos.z,24,BoomboxItem.elapsed(b)*50);
    }else{
     if(BoomboxItem.data(disc).contains("customdiscs"))throw new IllegalStateException("CustomDiscs update required");
     var playable=disc.get(DataComponents.JUKEBOX_PLAYABLE);if(playable==null)throw new IllegalStateException("Not a record");var song=playable.song().value();s.sound=song.soundEvent().value().location().toString();s.duration=song.lengthInTicks();
    }sessions.put(id,s);
   }catch(Exception e){BoomboxItem.playing(b,false);if(carrier!=null)carrier.sendOverlayMessage(Component.literal("Не удалось загрузить пластинку. Обновите CustomDiscs и Voice Chat."));return;}
  }
  if(s==null)return;
  if(s.audio!=null)try{
   if(!(boolean)s.audio.getClass().getMethod("running").invoke(s.audio)){finish(b);return;}
   s.audio.getClass().getMethod("update",double.class,double.class,double.class,int.class,boolean.class).invoke(s.audio,pos.x,pos.y,pos.z,BoomboxItem.volume(b),BoomboxItem.paused(b));
  }catch(Exception e){BoomboxItem.playing(b,false);close(id);return;}
  if(!BoomboxItem.paused(b)){
   if(s.duration>0&&BoomboxItem.elapsed(b)>=s.duration){finish(b);return;}
   ((BoomboxItem)b.getItem()).setStoredEnergy(b,energy-BoomboxItem.DRAIN);BoomboxItem.elapsed(b,BoomboxItem.elapsed(b)+1);
  }
 }
 private static void finish(ItemStack b){int next=BoomboxItem.next(b,1);detach(b);BoomboxItem.elapsed(b,0);if(next<0){BoomboxItem.playing(b,false);return;}BoomboxItem.selected(b,next);}
 private static void track(ItemStack b,int slot){detach(b);BoomboxItem.selected(b,slot);BoomboxItem.elapsed(b,0);BoomboxItem.playing(b,true);CustomData.update(DataComponents.CUSTOM_DATA,b,t->t.putBoolean("boombox_paused",false));}
 private static void close(String id){var s=sessions.remove(id);if(s!=null&&s.audio instanceof AutoCloseable a)try{a.close();}catch(Exception ignored){}}
 public static void detach(ItemStack b){if(!b.isEmpty())close(BoomboxItem.id(b));}
 public static void stop(ServerPlayer p){for(var b:carried(p))detach(b);}
 private static View view(ItemStack b,Vec3 p,int entity,boolean shoulder){var s=sessions.get(BoomboxItem.id(b));var tag=BoomboxItem.data(b);return new View(BoomboxItem.id(b),entity,shoulder,p.x,p.y,p.z,s==null?"":s.sound,s==null?0:s.serial,BoomboxItem.playing(b),BoomboxItem.paused(b),BoomboxItem.elapsed(b)/20,(int)(100*((BoomboxItem)b.getItem()).getStoredEnergy(b)/BoomboxItem.CAPACITY),BoomboxItem.volume(b),BoomboxItem.title(b),BoomboxItem.skin(b),tag.getStringOr("boombox_owner",""),tag.getLongOr("boombox_button_until",0),tag.getStringOr("boombox_button",""),BoomboxItem.elapsed(b),amplitude(s),BoomboxItem.strapColor(b),BoomboxItem.selected(b),BoomboxItem.discs(b).stream().map(BoomboxItem::titleOf).toList());}
 private static float amplitude(Session s){if(s==null||s.audio==null)return 0;try{return ((Number)s.audio.getClass().getMethod("amplitude").invoke(s.audio)).floatValue();}catch(ReflectiveOperationException e){return 0;}}
 private static void sync(ItemStack b,ServerLevel l,Vec3 pos,int entity,boolean shoulder,ServerPlayer owner){
  var payload=new BoomboxPayload(PhoneData.JSON.toJson(view(b,pos,entity,shoulder)));
  for(var p:l.players())if((p==owner||p.distanceToSqr(pos)<64*64)&&ServerPlayNetworking.canSend(p,BoomboxPayload.TYPE))ServerPlayNetworking.send(p,payload);
 }
 static boolean accessible(ServerPlayer p,ItemStack target){
  if(carried(p).stream().anyMatch(b->b==target))return true;
  return placed.stream().anyMatch(b->!b.isRemoved()&&b.getLevel()==p.level()&&b.box==target&&BoomboxItem.data(target).getStringOr("boombox_owner","").equals(p.getUUID().toString())&&p.distanceToSqr(Vec3.atCenterOf(b.getBlockPos()))<=24*24);
 }
 private static ItemStack controlled(ServerPlayer p){
  if(p.getMainHandItem().is(Vaporworks.BOOMBOX))return p.getMainHandItem();if(p.getOffhandItem().is(Vaporworks.BOOMBOX))return p.getOffhandItem();var boxes=carried(p);if(!boxes.isEmpty())return boxes.getFirst();
  return placed.stream().filter(b->!b.isRemoved()&&b.getLevel()==p.level()&&!b.box.isEmpty()&&BoomboxItem.data(b.box).getStringOr("boombox_owner","").equals(p.getUUID().toString())&&p.distanceToSqr(Vec3.atCenterOf(b.getBlockPos()))<=24*24).min(Comparator.comparingDouble(b->p.distanceToSqr(Vec3.atCenterOf(b.getBlockPos())))).map(b->b.box).orElse(ItemStack.EMPTY);
 }
 public static String phone(ServerPlayer p,String action,int value){return phone(p,action,value,"");}
 public static String phone(ServerPlayer p,String action,int value,String id){var b=controlled(p);if(!id.isEmpty()){b=carried(p).stream().filter(s->BoomboxItem.id(s).equals(id)).findFirst().orElse(ItemStack.EMPTY);if(b.isEmpty())b=placed.stream().filter(s->!s.isRemoved()&&s.getLevel()==p.level()&&!s.box.isEmpty()&&BoomboxItem.id(s.box).equals(id)&&BoomboxItem.data(s.box).getStringOr("boombox_owner","").equals(p.getUUID().toString())&&p.distanceToSqr(Vec3.atCenterOf(s.getBlockPos()))<=24*24).map(s->s.box).findFirst().orElse(ItemStack.EMPTY);}if(b.isEmpty())return "Рядом нет вашего бумбокса";String result=control(p,b,action,value);for(var placedBox:placed)if(placedBox.box==b)placedBox.changed();return result;}
 public static String control(ServerPlayer p,ItemStack b,String action,int value){
  switch(action){
   case "inventory"->{ItemStack target=b;BoomboxInventory.open(p,b,()->accessible(p,target),()->{for(var entry:placed)if(entry.box==target)entry.changed();});}
   case "next","previous"->{int slot=BoomboxItem.next(b,action.equals("next")?1:-1);if(slot<0)return "Вставьте пластинку";track(b,slot);}
   case "track"->{if(value<0||value>=BoomboxItem.SLOTS||BoomboxItem.discs(b).get(value).isEmpty())return "Пустой слот";track(b,value);}
   case "seek"->{if(BoomboxItem.disc(b).isEmpty())return "Вставьте пластинку";long ticks=(long)BoomboxItem.elapsed(b)+Math.clamp(value,-30,30)*20L;var song=BoomboxItem.disc(b).get(DataComponents.JUKEBOX_PLAYABLE);int max=song==null?Integer.MAX_VALUE:Math.max(0,song.song().value().lengthInTicks()-1);if(BoomboxItem.data(BoomboxItem.disc(b)).contains("customdiscs"))max=Integer.MAX_VALUE;detach(b);BoomboxItem.elapsed(b,(int)Math.clamp(ticks,0,max));}
   case "pause"->{if(BoomboxItem.disc(b).isEmpty())return "Вставьте пластинку";boolean paused=BoomboxItem.playing(b)&&!BoomboxItem.paused(b);BoomboxItem.playing(b,true);CustomData.update(DataComponents.CUSTOM_DATA,b,t->t.putBoolean("boombox_paused",paused));}
   case "stop"->{BoomboxItem.playing(b,false);detach(b);BoomboxItem.elapsed(b,0);CustomData.update(DataComponents.CUSTOM_DATA,b,t->t.putBoolean("boombox_paused",false));}
   case "power"->{boolean on=!BoomboxItem.playing(b);BoomboxItem.playing(b,on);CustomData.update(DataComponents.CUSTOM_DATA,b,t->t.putBoolean("boombox_paused",false));if(!on){detach(b);BoomboxItem.elapsed(b,0);}}
   case "volume", "volumeup", "volumedown"->{int v=Math.clamp(action.equals("volume")?value:BoomboxItem.volume(b)+(action.equals("volumeup")?10:-10),0,100);CustomData.update(DataComponents.CUSTOM_DATA,b,t->t.putInt("boombox_volume",v));}
   case "eject"->{var disc=BoomboxItem.disc(b);if(disc.isEmpty())return "Нет пластинки";BoomboxItem.playing(b,false);detach(b);BoomboxItem.disc(b,ItemStack.EMPTY);BoomboxItem.elapsed(b,0);if(!p.getInventory().add(disc))p.drop(disc,false,net.minecraft.util.Prediction.SERVER_ONLY);}
   case "strapcolor"->{if(value<0||value>0xffffff)return "Значения RGB: от 0 до 255";BoomboxItem.strapColor(b,value);}
   case "skin"->{if(value<0||value>=BoomboxItem.SKINS.size())return "Неизвестное оформление";String skin=BoomboxItem.SKINS.get(value);if(BoomboxItem.skin(b).equals(skin))return "Это оформление уже выбрано";try{if(!BuyerEconomy.available()||!BuyerEconomy.withdraw(p.getUUID(),PhoneEconomyConfig.boomboxSkinPrice,"vaporworks_boombox_skin","Оформление бумбокса"))return "Недостаточно модсов";}catch(ReflectiveOperationException e){return "Оплата недоступна";}BoomboxItem.skin(b,skin);}
   default->{return "Неизвестное действие";}
  }
  BoomboxItem.press(b,p.level().getGameTime(),action);p.inventoryMenu.broadcastChanges();return "";
 }
 public static String purchase(ServerPlayer p){
  if(p.getInventory().getFreeSlot()<0)return "Освободите место в инвентаре";
  if(!BuyerEconomy.available())return "Оплата модсами недоступна";
  try{if(!BuyerEconomy.withdraw(p.getUUID(),PhoneEconomyConfig.boomboxPrice,"vaporworks_boombox","Бумбокс"))return "Недостаточно модсов";}catch(ReflectiveOperationException e){return "Не удалось провести оплату";}
  var box=new ItemStack(Vaporworks.BOOMBOX);((BoomboxItem)box.getItem()).setStoredEnergy(box,BoomboxItem.CAPACITY);BoomboxItem.owner(box,p);BoomboxItem.skin(box,"black");p.getInventory().add(box);p.inventoryMenu.broadcastChanges();return "Бумбокс куплен и полностью заряжен";
 }
 private BoomboxService(){}
}
