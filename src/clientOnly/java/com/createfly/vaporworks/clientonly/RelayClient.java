package com.createfly.vaporworks.clientonly;

import com.google.gson.*;
import net.minecraft.client.Minecraft;
import net.fabricmc.loader.api.FabricLoader;
import java.net.*;
import java.io.IOException;
import java.net.http.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Signed HTTP relay protocol. No custom payload is ever sent to the Minecraft server. */
public final class RelayClient {
    public static final Path DIR=FabricLoader.getInstance().getConfigDir().resolve("vaporworks-client");
    private static final Gson GSON=new GsonBuilder().setPrettyPrinting().create();
    private static final ExecutorService IO=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"Vaporworks relay");t.setDaemon(true);return t;});
    private static final HttpClient HTTP=HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(5)).followRedirects(HttpClient.Redirect.NEVER).build();
    private static final AtomicBoolean BUSY=new AtomicBoolean();
    private record Pending(String room,JsonObject data){}
    private static final ArrayBlockingQueue<Pending> OUT=new ArrayBlockingQueue<>(64);
    private static Identity identity;
    public static volatile String endpoint="",status="Сервис не настроен",account="",room="";
    public static volatile JsonObject view=new JsonObject();
    private static volatile JsonArray history=new JsonArray();
    private static volatile long generation;
    private static long nextPoll;
    private static String loaded="";
    private static long cursor,eventCursor;
    public static void init(){
        try{
            identity=new Identity(DIR);account=identity.account();Path config=DIR.resolve("relay.properties");
            Properties p=new Properties();if(Files.exists(config))try(var in=Files.newInputStream(config)){p.load(in);}
            endpoint=p.getProperty("endpoint","");
        }catch(Exception e){status="Ошибка ключа: "+e.getMessage();ClientMod.LOG.error("Cannot load relay identity",e);}
    }
    public static String normalizeRoom(String address){
        String v=address.strip().toLowerCase(Locale.ROOT);if(v.endsWith(":25565"))v=v.substring(0,v.length()-6);if(v.endsWith("."))v=v.substring(0,v.length()-1);return v;
    }
    public static void configure(String value){
        try{
            value=value.strip();
            if(!value.isEmpty()){
                URI u=URI.create(value);String host=u.getHost();
                if(host==null||u.getUserInfo()!=null||u.getQuery()!=null||u.getFragment()!=null||!("https".equals(u.getScheme())||("http".equals(u.getScheme())&&Set.of("localhost","127.0.0.1","[::1]").contains(host))))throw new IllegalArgumentException("Нужен HTTPS URL; HTTP разрешён только localhost");
            }
            Properties p=new Properties();p.setProperty("endpoint",value);Files.createDirectories(DIR);
            try(var out=Files.newOutputStream(DIR.resolve("relay.properties"))){p.store(out,"Vaporworks relay endpoint, e.g. https://relay.example.org/api");}
            endpoint=value;generation++;view=new JsonObject();history=new JsonArray();OUT.clear();nextPoll=0;status=value.isEmpty()?"Сервис отключён":"Подключение…";
        }catch(Exception e){status=e.getMessage();}
    }
    public static void tick(Minecraft mc){
        String current=mc.player==null||mc.getCurrentServer()==null?"":normalizeRoom(mc.getCurrentServer().ip);
        if(!current.equals(room)){room=current;generation++;view=new JsonObject();history=new JsonArray();OUT.clear();nextPoll=0;}
        if(room.isEmpty()||endpoint.isEmpty()||identity==null)return;
        long now=System.currentTimeMillis();if(now<nextPoll||!BUSY.compareAndSet(false,true))return;
        nextPoll=now+500;
        final String scope=room,url=endpoint,nick=mc.player.getName().getString(),uuid=mc.player.getUUID().toString(),dimension=mc.level.dimension().identifier().toString();final long gen=generation;
        IO.execute(()->{
            try{
                String cacheKey=cacheKey(url,scope);
                if(!loaded.equals(cacheKey+"|"+gen)){
                    loaded=cacheKey+"|"+gen;cursor=eventCursor=0;Path path=DIR.resolve("history-"+cacheKey+".json");
                    JsonArray old=Files.exists(path)?JsonParser.parseString(Files.readString(path)).getAsJsonArray():new JsonArray();
                    if(gen==generation){history=old;for(var e:old)cursor=Math.max(cursor,e.getAsJsonObject().get("id").getAsLong());}
                }
                Pending pending=OUT.poll();JsonObject data=pending!=null&&pending.room.equals(scope)?pending.data:new JsonObject();
                if(!data.has("op"))data.addProperty("op","sync");
                data.addProperty("room",scope);data.addProperty("nick",nick);data.addProperty("uuid",uuid);data.addProperty("dimension",dimension);data.addProperty("cursor",cursor);data.addProperty("eventCursor",eventCursor);
                String payload=Base64.getEncoder().encodeToString(GSON.toJson(data).getBytes(StandardCharsets.UTF_8));long timestamp=System.currentTimeMillis()/1000;String nonce=UUID.randomUUID().toString();
                JsonObject envelope=new JsonObject();envelope.addProperty("key",identity.publicKey());envelope.addProperty("timestamp",timestamp);envelope.addProperty("nonce",nonce);envelope.addProperty("payload",payload);envelope.addProperty("signature",identity.sign(timestamp+"\n"+nonce+"\n"+payload));
                var request=HttpRequest.newBuilder(URI.create(url)).timeout(java.time.Duration.ofSeconds(8)).header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(envelope))).build();
                var response=HTTP.send(request,HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                if(response.body().length()>2_000_000)throw new IOException("Ответ сервиса слишком большой");
                JsonObject result=JsonParser.parseString(response.body()).getAsJsonObject();
                if(response.statusCode()!=200)throw new IOException(result.has("error")?result.get("error").getAsString():"HTTP "+response.statusCode());
                if(gen!=generation)return;
                JsonArray merged=history.deepCopy();for(var e:result.getAsJsonArray("messages"))merged.add(e);
                while(merged.size()>2000)merged.remove(0);
                if(!result.getAsJsonArray("messages").isEmpty()){
                    Path target=DIR.resolve("history-"+cacheKey+".json"),temp=Files.createTempFile(DIR,"history-",".tmp");
                    try{Files.writeString(temp,GSON.toJson(merged));Files.move(temp,target,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}finally{Files.deleteIfExists(temp);}
                }
                history=merged;cursor=result.get("cursor").getAsLong();eventCursor=result.get("eventCursor").getAsLong();view=result;status="Подключено · "+scope;
                mc.execute(()->{if(gen==generation)for(var e:result.getAsJsonArray("events"))ClientSmoke.remote(e.getAsJsonObject());});
            }catch(Exception e){if(gen==generation){status="Нет связи: "+e.getMessage();nextPoll=System.currentTimeMillis()+4000;}}
            finally{BUSY.set(false);}
        });
    }
    private static String cacheKey(String url,String room)throws Exception{return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest((url+"\n"+room).getBytes(StandardCharsets.UTF_8))).substring(0,24);}
    public static void send(JsonObject data){if(endpoint.isEmpty()||room.isEmpty()){status="Настрой сервис и подключись к серверу";return;}if(!OUT.offer(new Pending(room,data.deepCopy())))status="Очередь заполнена, повтори позже";}
    public static void message(String target,String text){JsonObject p=new JsonObject();p.addProperty("op","message");p.addProperty("target",target);p.addProperty("body",text);send(p);}
    public static void group(String name,List<String> members){JsonObject p=new JsonObject();p.addProperty("op","group");p.addProperty("name",name);p.add("members",GSON.toJsonTree(members));send(p);}
    public static JsonArray messages(){return history;}
    public static JsonArray list(String name){var v=view;return v.has(name)?v.getAsJsonArray(name):new JsonArray();}
    public static void close(){IO.shutdownNow();HTTP.close();}
    private RelayClient(){}
}
