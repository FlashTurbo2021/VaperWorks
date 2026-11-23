package com.createfly.vaporworks;

import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/** The server owns media identity, storage paths and access checks. */
public final class PhoneRounds {
    private static final int CHUNK=24576;
    private static final Map<UUID,Transfer> transfers=new HashMap<>();
    private static final Map<UUID,Long> cooldown=new HashMap<>(),downloads=new HashMap<>();
    private static final class Transfer {
        final UUID id;final String target;final int size;final ItemStack phone;final boolean download;
        final ByteArrayOutputStream buffer=new ByteArrayOutputStream();byte[] data;int offset;long touched=System.currentTimeMillis();Thread worker;boolean waiting;
        Transfer(ServerPlayer p,UUID id,String target,int size,boolean download){this.id=id;this.target=target;this.size=size;this.phone=PhoneService.heldPhone(p);this.download=download;}
    }
    public static void init(){
        PayloadTypeRegistry.serverboundPlay().register(PhonePayload.Round.UP,PhonePayload.Round.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PhonePayload.Round.DOWN,PhonePayload.Round.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(PhonePayload.Round.UP,(a,c)->c.server().execute(()->handle(c.player(),a)));
    }
    private static void reply(ServerPlayer p,String op,UUID id,String text,int value,byte[] bytes){if(p.connection!=null&&ServerPlayNetworking.canSend(p,PhonePayload.Round.DOWN))ServerPlayNetworking.send(p,new PhonePayload.Round("s_"+op,id,text,value,bytes));}
    private static void error(ServerPlayer p,UUID id,String text){cancel(p.getUUID());reply(p,"error",id,text,0,new byte[0]);}
    static boolean owns(ServerPlayer p,UUID id){var a=PhoneService.accounts(p).get(p.getUUID().toString());return PhoneSupport.ownsMedia(p,"round",id.toString())||(a!=null&&a.messages().stream().anyMatch(m->m.mediaKind().equals("round")&&id.toString().equals(m.ref())));}
    private static boolean valid(ServerPlayer p,Transfer t){return PhoneService.activeSession(p)&&PhoneService.heldPhone(p)==t.phone&&(t.download?owns(p,t.id):PhoneChat.canSend(p,t.target));}
    private static Path path(ServerPlayer p,UUID id){return PhoneComms.directory(p.level().getServer()).resolve("rounds").resolve(id+".vwr");}
    static void handle(ServerPlayer p,PhonePayload.Round a){
        if(a.operation().equals("cancel")){var t=transfers.get(p.getUUID());if(t!=null&&t.id.equals(a.id()))cancel(p.getUUID());return;}
        if(!PhoneService.activeSession(p)){error(p,a.id(),"Откройте заряженный телефон");return;}
        var t=transfers.get(p.getUUID());
        if(a.operation().equals("start")||a.operation().equals("get")){
            if(t!=null||transfers.size()>=4){reply(p,"error",a.id(),"Загрузка уже идёт или сервер занят",0,new byte[0]);return;}
            var limiter=a.operation().equals("get")?downloads:cooldown;long delay=a.operation().equals("get")?250:2000;
            long now=System.currentTimeMillis();if(now-limiter.getOrDefault(p.getUUID(),0L)<delay){reply(p,"error",a.id(),"Подождите перед загрузкой",0,new byte[0]);return;}limiter.put(p.getUUID(),now);
            if(a.operation().equals("get")){
                if(!owns(p,a.id())){error(p,a.id(),"Нет доступа к кружку");return;}
                try{var file=path(p,a.id());long size=Files.size(file);if(size<1||size>PhoneRoundData.MAX_SIZE)throw new IOException();t=new Transfer(p,a.id(),"",(int)size,true);transfers.put(p.getUUID(),t);var current=t;var server=p.level().getServer();current.worker=Thread.ofVirtual().start(()->{try{byte[] bytes=Files.readAllBytes(file);server.execute(()->{if(transfers.get(p.getUUID())!=current)return;if(!valid(p,current)||bytes.length!=current.size){error(p,current.id,"Загрузка отменена");return;}current.data=bytes;current.worker=null;sendChunk(p,current);});}catch(IOException e){server.execute(()->{if(transfers.get(p.getUUID())==current)error(p,current.id,"Кружок недоступен");});}});}catch(IOException e){error(p,a.id(),"Кружок недоступен");}return;
            }
            if(a.value()<1||a.value()>PhoneRoundData.MAX_SIZE||!PhoneChat.canSend(p,a.target())){error(p,a.id(),"Неверный кружок или получатель");return;}
            t=new Transfer(p,UUID.randomUUID(),a.target(),a.value(),false);transfers.put(p.getUUID(),t);
            // Echo the server-generated identity in the acknowledgement.
            reply(p,"ready",t.id,"",0,new byte[0]);return;
        }
        if(t==null||!t.id.equals(a.id()))return;
        if(!valid(p,t)){error(p,a.id(),"Загрузка отменена");return;}t.touched=System.currentTimeMillis();
        if(t.download){if(a.operation().equals("next")&&a.value()==t.offset&&t.data!=null)sendChunk(p,t);return;}
        if(!a.operation().equals("chunk")||t.worker!=null||t.waiting)return;
        if(a.value()!=t.offset||a.bytes().length<1||a.bytes().length>CHUNK||a.bytes().length>t.size-t.offset){error(p,a.id(),"Повреждённая загрузка");return;}
        t.buffer.writeBytes(a.bytes());t.offset+=a.bytes().length;
        var currentUpload=t;t.waiting=true;
        if(!PhoneTransfers.queue(p,"Отправка кружка",a.bytes().length,()->{
            currentUpload.waiting=false;
            if(transfers.get(p.getUUID())==currentUpload&&valid(p,currentUpload))acceptChunk(p,currentUpload);
            else cancel(p.getUUID());
        })){t.waiting=false;error(p,t.id,"Дождитесь текущей передачи");}
    }
    private static void acceptChunk(ServerPlayer p,Transfer t){
        t.touched=System.currentTimeMillis();
        if(t.offset<t.size){reply(p,"ack",t.id,"",t.offset,new byte[0]);return;}
        var current=t;var server=p.level().getServer();byte[] bytes=t.buffer.toByteArray();t.buffer.reset();Path file=path(p,t.id);
        t.worker=Thread.ofVirtual().start(()->{
            Path temporary=null;PhoneRoundData media=null;String problem=null;
            try{media=PhoneRoundData.decode(bytes);PhoneRoundData.validateImages(media);Files.createDirectories(file.getParent());temporary=Files.createTempFile(file.getParent(),"draft-",".tmp");Files.write(temporary,bytes);}catch(Exception e){problem="Не удалось проверить видео и звук";}
            if(Thread.currentThread().isInterrupted()||server.isStopped()){if(temporary!=null)try{Files.deleteIfExists(temporary);}catch(IOException ignored){}return;}
            var result=media;var staged=temporary;var failure=problem;
            server.execute(()->{try{
                if(transfers.get(p.getUUID())!=current||!valid(p,current))return;
                if(failure!=null){error(p,current.id,failure);return;}
                String flood=PhoneChat.flood(p.getUUID(),"round:"+current.id,System.currentTimeMillis());if(!flood.isEmpty()){error(p,current.id,flood);return;}
                Files.move(staged,file,StandardCopyOption.ATOMIC_MOVE);
                if(!PhoneChat.deliver(p,current.target,"round",current.id.toString(),(result.duration()+999)/1000,"Видеосообщение",System.currentTimeMillis())){Files.deleteIfExists(file);error(p,current.id,"Чат недоступен");return;}
                transfers.remove(p.getUUID());reply(p,"sent",current.id,"Кружок отправлен",current.size,new byte[0]);
            }catch(IOException e){error(p,current.id,"Не удалось сохранить кружок");}finally{if(staged!=null)try{Files.deleteIfExists(staged);}catch(IOException ignored){}}});
        });
    }
    private static void sendChunk(ServerPlayer p,Transfer t){
        if(t.waiting)return;
        if(t.offset>=t.size){transfers.remove(p.getUUID());return;}
        int end=Math.min(t.size,t.offset+CHUNK);byte[] part=Arrays.copyOfRange(t.data,t.offset,end);t.waiting=true;
        if(!PhoneTransfers.queue(p,"Загрузка кружка",part.length,()->{
            t.waiting=false;
            if(transfers.get(p.getUUID())!=t||!valid(p,t)){cancel(p.getUUID());return;}
            reply(p,"data",t.id,Integer.toString(t.size),t.offset,part);t.offset=end;t.touched=System.currentTimeMillis();
        })){t.waiting=false;error(p,t.id,"Дождитесь текущей передачи");}
    }
    public static void cancel(UUID id){var t=transfers.remove(id);if(t!=null){if(t.worker!=null)t.worker.interrupt();if(t.waiting)PhoneTransfers.cancel(id);}}
    public static void tick(net.minecraft.server.MinecraftServer server){
        for(var e:new ArrayList<>(transfers.entrySet())){
            var p=server.getPlayerList().getPlayer(e.getKey());var t=e.getValue();
            if(p==null||!valid(p,t)){cancel(e.getKey());continue;}
            if((!t.waiting&&System.currentTimeMillis()-t.touched>90000)||(t.waiting&&PhoneTransfers.label(e.getKey()).isEmpty()))error(p,t.id,"Передача кружка прервана");
        }
    }
    public static void clear(){for(var id:List.copyOf(transfers.keySet()))cancel(id);cooldown.clear();downloads.clear();}
    private PhoneRounds(){}
}
