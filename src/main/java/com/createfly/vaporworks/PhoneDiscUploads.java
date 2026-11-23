package com.createfly.vaporworks;

import net.fabricmc.fabric.api.networking.v1.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import java.nio.file.*;
import java.io.*;
import java.lang.reflect.*;
import java.util.*;

/** Server owns staging paths, disc identity, price, and the final transaction. */
public final class PhoneDiscUploads {
    public static final int MAX_SIZE=20*1024*1024, CHUNK=24576;
    private static final Map<UUID,Upload> uploads=new HashMap<>();
    private static final Map<UUID,Long> cooldown=new HashMap<>();
    private static final class Upload {
        final PhonePayload.DiscStart start;
        final ItemStack original,phone;
        final Path file;
        OutputStream output;
        int offset;
        long touched=System.currentTimeMillis();
        Thread worker;
        volatile String stored;
        Upload(PhonePayload.DiscStart s,ServerPlayer p,Path f) throws IOException {
            start=s;original=p.getInventory().getItem(s.slot()).copy();phone=PhoneService.heldPhone(p);file=f;output=Files.newOutputStream(f);
        }
    }
    private static Class<?> bridge() throws ClassNotFoundException {return Class.forName("space.subkek.customdiscs.fabric.PhoneRecording");}
    public static void init() {
        PayloadTypeRegistry.serverboundPlay().register(PhonePayload.DiscStart.TYPE,PhonePayload.DiscStart.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(PhonePayload.DiscChunk.TYPE,PhonePayload.DiscChunk.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PhonePayload.DiscProgress.TYPE,PhonePayload.DiscProgress.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(PhonePayload.DiscStart.TYPE,(a,c)->c.server().execute(()->start(c.player(),a)));
        ServerPlayNetworking.registerGlobalReceiver(PhonePayload.DiscChunk.TYPE,(a,c)->c.server().execute(()->chunk(c.player(),a)));
    }
    static void start(ServerPlayer p,PhonePayload.DiscStart s) {
        String error=null;
        if(!PhoneService.activeSession(p))error="Откройте телефон";
        else if(uploads.containsKey(p.getUUID()))error="Запись уже загружается";
        else if(uploads.size()>=4)error="Сервер занят, попробуйте позже";
        else if(System.currentTimeMillis()-cooldown.getOrDefault(p.getUUID(),0L)<3000)error="Подождите перед следующей загрузкой";
        else if(s.slot()<0||s.slot()>=36||s.size()<1||s.size()>MAX_SIZE||!Set.of("mp3","ogg").contains(s.extension()))error="Выберите MP3/OGG до 20 МБ";
        if(error!=null){reply(p,s.id(),0,error,true);return;}
        cooldown.put(p.getUUID(),System.currentTimeMillis());
        try {
            bridge().getMethod("importAudio",Path.class,String.class);
            // Validate item/title before allocating upload storage. Local source is checked after import.
            bridge().getMethod("validate",ItemStack.class,String.class).invoke(null,p.getInventory().getItem(s.slot()),s.name());
            if(!BuyerEconomy.available()||BuyerEconomy.balance(p.getUUID())<PhoneDiscs.price)throw new IllegalArgumentException("Недостаточно модсов KPKH Buyer");
            Path directory=FabricLoader.getInstance().getConfigDir().resolve("vaporworks-disc-uploads");Files.createDirectories(directory);
            Path file=Files.createTempFile(directory,"upload-","."+s.extension());
            try{uploads.put(p.getUUID(),new Upload(s,p,file));}catch(Exception e){Files.deleteIfExists(file);throw e;}
            reply(p,s.id(),0,"Загрузка…",false);
        }catch(Throwable e){reply(p,s.id(),0,message(e),true);}
    }
    static void chunk(ServerPlayer p,PhonePayload.DiscChunk c) {
        Upload u=uploads.get(p.getUUID());if(u==null||!u.start.id().equals(c.id())||u.worker!=null)return;
        if(!valid(p,u)||c.offset()!=u.offset||c.bytes().length<1||c.bytes().length>CHUNK||c.bytes().length>u.start.size()-u.offset){fail(p,u,"Загрузка отменена");return;}
        try {
            u.output.write(c.bytes());u.offset+=c.bytes().length;u.touched=System.currentTimeMillis();
            if(u.offset==u.start.size()) {
                u.output.close();u.output=null;
                reply(p,c.id(),u.offset,"Проверка звука…",false);
                var server=p.level().getServer();
                u.worker=Thread.ofVirtual().name("phone-disc-import").unstarted(()->{
                    String stored=null;String error=null;
                    try{stored=(String)bridge().getMethod("importAudio",Path.class,String.class).invoke(null,u.file,u.start.extension());}
                    catch(Throwable e){error=message(e);}
                    u.stored=stored;
                    String result=stored,problem=error;
                    if(Thread.currentThread().isInterrupted()||server.isStopped()){discard(result);return;}
                    server.execute(()->finish(p,u,result,problem));
                });u.worker.start();
            }else reply(p,c.id(),u.offset,"Загрузка…",false);
        }catch(IOException e){fail(p,u,"Не удалось сохранить файл");}
    }
    private static boolean valid(ServerPlayer p,Upload u){return PhoneService.activeSession(p)&&PhoneService.heldPhone(p)==u.phone&&ItemStack.matches(p.getInventory().getItem(u.start.slot()),u.original);}
    private static void finish(ServerPlayer p,Upload u,String stored,String error) {
        if(uploads.get(p.getUUID())!=u){discard(stored);return;}
        boolean committed=false;String status=error;
        try {
            if(error!=null) return;
            if(!valid(p,u)){status="Запись отменена: телефон или пластинка изменились";return;}
            ItemStack recorded=(ItemStack)bridge().getMethod("prepareLocal",ItemStack.class,String.class,String.class).invoke(null,u.original,stored,u.start.name());
            if(!BuyerEconomy.withdraw(p.getUUID(),PhoneDiscs.price,"vaporworks_disc","Запись музыкальной пластинки")){status="Недостаточно модсов KPKH Buyer";return;}
            p.getInventory().setItem(u.start.slot(),recorded);committed=true;u.stored=null;p.inventoryMenu.broadcastChanges();
            status="Пластинка записана · −"+PhoneDiscs.price+" модсов";
        }catch(Throwable e){status=message(e);}
        finally {
            if(!committed)discard(stored);
            uploads.remove(p.getUUID());cleanup(u);
            reply(p,u.start.id(),u.offset,status==null?"Не удалось записать пластинку":status,true);
            PhoneService.send(p,PhoneService.accounts(p),false,"",-1,-1,-1,0);
        }
    }
    private static String message(Throwable e){while(e instanceof InvocationTargetException&&e.getCause()!=null)e=e.getCause();return e instanceof IllegalArgumentException?e.getMessage():"Не удалось проверить аудио. Обновите CustomDiscs";}
    private static void discard(String file){if(file!=null)try{bridge().getMethod("discardAudio",String.class).invoke(null,file);}catch(Exception ignored){}}
    private static void reply(ServerPlayer p,UUID id,int offset,String text,boolean done){if(p.connection!=null&&ServerPlayNetworking.canSend(p,PhonePayload.DiscProgress.TYPE))ServerPlayNetworking.send(p,new PhonePayload.DiscProgress(id,offset,text,done));}
    private static void fail(ServerPlayer p,Upload u,String text){cancel(p.getUUID());reply(p,u.start.id(),u.offset,text,true);}
    public static void cancel(UUID id){Upload u=uploads.remove(id);if(u!=null){if(u.worker!=null)u.worker.interrupt();cleanup(u);}}
    private static void cleanup(Upload u){discard(u.stored);u.stored=null;try{if(u.output!=null)u.output.close();}catch(IOException ignored){}try{Files.deleteIfExists(u.file);}catch(IOException ignored){}}
    public static void tick(net.minecraft.server.MinecraftServer server){for(var e:new ArrayList<>(uploads.entrySet())){var p=server.getPlayerList().getPlayer(e.getKey());if(p==null||!valid(p,e.getValue())||System.currentTimeMillis()-e.getValue().touched>90000){if(p!=null)fail(p,e.getValue(),"Время загрузки истекло");else cancel(e.getKey());}}}
    public static void clear(){for(UUID id:new ArrayList<>(uploads.keySet()))cancel(id);cooldown.clear();}
    private PhoneDiscUploads(){}
}
