package com.createfly.vaporworks;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.network.chat.Component;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import java.util.*;
import java.nio.file.*;
import java.io.*;

/** Server-thread call state and durable voice-note storage. */
public final class PhoneComms {
    record Call(UUID caller,UUID callee,long started,boolean active){}
    record Recording(String target,long started){}
    private static final Map<UUID,Call> CALLS=new HashMap<>();
    private static final Map<UUID,Recording> RECORDINGS=new HashMap<>();
    private static final Map<UUID,Long> LAST_DIAL=new HashMap<>();
    public record State(String phase,String peer,String name,boolean voiceReady,boolean recording,int seconds,String status,int signal,String transfer,int progress){
        public State(String phase,String peer,String name,boolean voiceReady,boolean recording,int seconds,String status){this(phase,peer,name,voiceReady,recording,seconds,status,2,"",0);}
    }
    static State state(ServerPlayer p,String status){
        Call c=CALLS.get(p.getUUID());UUID other=c==null?null:(c.caller.equals(p.getUUID())?c.callee:c.caller);
        var account=other==null?null:PhoneService.accounts(p).get(other.toString());
        var r=RECORDINGS.get(p.getUUID());
        return new State(c==null?"idle":c.active?"active":c.caller.equals(p.getUUID())?"outgoing":"incoming",
            other==null?"":other.toString(),account==null?"":account.name(),PhoneVoice.ready(p.getUUID()),r!=null,
            r==null?0:(int)Math.min(30,(System.currentTimeMillis()-r.started)/1000),status,CellularNetwork.bars(p),PhoneTransfers.label(p.getUUID()),PhoneTransfers.progress(p.getUUID()));
    }
    public static void push(ServerPlayer p,String status){
        if(p.connection!=null && ServerPlayNetworking.canSend(p,PhonePayload.Comms.TYPE))
            ServerPlayNetworking.send(p,new PhonePayload.Comms(state(p,status)));
    }
    static boolean handle(ServerPlayer p,PhonePayload.Action req,long now){
        UUID id=p.getUUID();MinecraftServer server=p.level().getServer();
        switch(req.action()){
            case "dial" -> {
                if(now-LAST_DIAL.getOrDefault(id,0L)<5000){push(p,"Подождите перед следующим вызовом");return true;}
                LAST_DIAL.put(id,now);
                UUID to;try{to=UUID.fromString(req.target());}catch(IllegalArgumentException e){return true;}
                var other=server.getPlayerList().getPlayer(to);
                if(to.equals(id)||!PhoneService.accounts(p).containsKey(to.toString()))return true;
                if(CALLS.containsKey(id)||RECORDINGS.containsKey(id)){push(p,"Уже идёт разговор или запись");return true;}
                if(other==null){push(p,"Абонент не в сети");return true;}
                if(CellularNetwork.bars(p)==0||CellularNetwork.bars(other)==0){push(p,"Нет сотовой связи у одного из абонентов");return true;}
                if(PhoneAlerts.phone(other).isEmpty()){push(p,"Абонент недоступен: нет заряженного телефона");return true;}
                if(CALLS.containsKey(to)||RECORDINGS.containsKey(to)){push(p,"Абонент занят");return true;}
                if(!PhoneVoice.ready(id)||!PhoneVoice.ready(to)){push(p,"Обоим нужен подключённый Simple Voice Chat");return true;}
                var call=new Call(id,to,now,false);CALLS.put(id,call);CALLS.put(to,call);
                push(p,"");push(other,"Входящий вызов");PhoneAlerts.ring(other);
                if(other.connection!=null)other.sendSystemMessage(Component.literal("Телефон: звонит "+p.getPlainTextName()));
            }
            case "accept" -> {
                Call c=CALLS.get(id);if(c==null||c.active||!c.callee.equals(id))return true;
                if(!PhoneVoice.ready(id)||!PhoneVoice.ready(c.caller)){end(server,id,"Нет голосового соединения");return true;}
                PhoneAlerts.stop(p);
                var active=new Call(c.caller,c.callee,now,true);CALLS.put(c.caller,active);CALLS.put(c.callee,active);
                PhoneVoice.backend.route(c.caller,c.callee);PhoneVoice.backend.route(c.callee,c.caller);
                var caller=server.getPlayerList().getPlayer(c.caller);int quality=caller==null?0:Math.min(CellularNetwork.bars(p),CellularNetwork.bars(caller));
                PhoneVoice.backend.signal(c.caller,quality);PhoneVoice.backend.signal(c.callee,quality);
                push(p,"");var other=server.getPlayerList().getPlayer(c.caller);if(other!=null)push(other,"");
            }
            case "callaudio" -> {
                Call c=CALLS.get(id);
                if(c!=null&&c.active&&PhoneVoice.backend!=null)PhoneVoice.backend.callAudio(id,(req.value()&1)!=0,(req.value()&2)!=0);
            }
            case "hangup" -> end(server,id,"Вызов завершён");
            case "record" -> {
                if(CALLS.containsKey(id)||RECORDINGS.containsKey(id)){push(p,"Уже идёт разговор или запись");return true;}
                if(!PhoneChat.canSend(p,req.target()))return true;
                if(!PhoneVoice.ready(id)){push(p,"Подключите микрофон Simple Voice Chat");return true;}
                RECORDINGS.put(id,new Recording(req.target(),System.currentTimeMillis()));PhoneVoice.backend.record(id);push(p,"Запись началась · микрофон включён");
            }
            case "recordstop" -> finish(p);
            case "recordcancel" -> {if(RECORDINGS.remove(id)!=null){PhoneVoice.stop(id);push(p,"Запись отменена");}}
            case "playvoice" -> {
                if(CALLS.containsKey(id)||RECORDINGS.containsKey(id))return true;
                boolean owned=PhoneSupport.ownsMedia(p,"voice",req.text())||PhoneService.accounts(p).get(id.toString()).messages().stream().anyMatch(m->m.mediaKind().equals("voice")&&Objects.equals(m.ref(),req.text()));
                if(!owned||!PhoneVoice.ready(id)){push(p,"Запись недоступна или голосовой чат не подключён");return true;}
                try{byte[][] frames=read(server,req.text());long bytes=Arrays.stream(frames).mapToLong(f->f.length+4L).sum();
                    if(!PhoneTransfers.queue(p,"Загрузка голосового",bytes,()->{if(!CALLS.containsKey(id)&&!RECORDINGS.containsKey(id)&&PhoneVoice.ready(id)){PhoneVoice.backend.play(id,frames);push(p,"Воспроизведение");}}))push(p,"Дождитесь текущей передачи");}
                catch(Exception e){push(p,"Не удалось прочитать голосовое сообщение");}
            }
            case "stopvoice" -> {PhoneTransfers.cancel(id);if(!CALLS.containsKey(id)&&!RECORDINGS.containsKey(id))PhoneVoice.stop(id);push(p,"Воспроизведение остановлено");}
            default -> {return false;}
        }
        return true;
    }
    static Path directory(MinecraftServer server){return server.getWorldPath(LevelResource.ROOT).resolve("vaporworks-phone-media");}
    static void write(MinecraftServer server,String ref,byte[][] frames)throws IOException{
        if(frames.length<1||frames.length>1500||Arrays.stream(frames).anyMatch(f->f.length>4096))throw new IOException("Invalid voice note");
        Path folder=directory(server);Files.createDirectories(folder);
        try(var files=Files.list(folder)){if(files.filter(f->f.toString().endsWith(".opusframes")).mapToLong(f->{try{return Files.size(f);}catch(IOException e){return 0;}}).sum()>256L*1024*1024)throw new IOException("Voice storage full");}
        Path target=folder.resolve(UUID.fromString(ref)+".opusframes");
        Path temp=Files.createTempFile(folder,"voice-",".tmp");
        try{
            try(var out=new DataOutputStream(Files.newOutputStream(temp))){out.writeInt(frames.length);for(byte[] frame:frames){out.writeInt(frame.length);out.write(frame);}}
            Files.move(temp,target,StandardCopyOption.ATOMIC_MOVE);
        }finally{Files.deleteIfExists(temp);}
    }
    static byte[][] read(MinecraftServer server,String ref)throws IOException{
        Path path=directory(server).resolve(UUID.fromString(ref)+".opusframes");
        if(Files.size(path)>6_150_004)throw new IOException("Oversize voice note");
        try(var in=new DataInputStream(Files.newInputStream(path))){
            int count=in.readInt();if(count<1||count>1500)throw new IOException("Invalid frames");byte[][] frames=new byte[count][];
            for(int i=0;i<count;i++){int n=in.readInt();if(n<0||n>4096)throw new IOException("Invalid frame");frames[i]=in.readNBytes(n);if(frames[i].length!=n)throw new EOFException();}
            return frames;
        }
    }
    private static void finish(ServerPlayer p){
        var r=RECORDINGS.remove(p.getUUID());if(r==null)return;
        var b=PhoneVoice.backend;byte[][] frames=b==null?new byte[0][]:b.finish(p.getUUID());
        if(frames.length==0||Arrays.stream(frames).allMatch(f->f.length==0)){push(p,"Звук не получен. Проверьте выбранный микрофон в Simple Voice Chat");return;}
        String ref=UUID.randomUUID().toString();
        long bytes=Arrays.stream(frames).mapToLong(f->f.length+4L).sum();
        if(!PhoneTransfers.queue(p,"Отправка голосового",bytes,()->{
            String flood=PhoneChat.flood(p.getUUID(),"voice:"+ref,System.currentTimeMillis());
            if(!flood.isEmpty()||!PhoneChat.canSend(p,r.target)){push(p,flood.isEmpty()?"Чат недоступен":flood);return;}
            try{
                write(p.level().getServer(),ref,frames);
                if(PhoneChat.deliver(p,r.target,"voice",ref,(frames.length+49)/50,"Голосовое сообщение",System.currentTimeMillis()))push(p,"Голосовое отправлено");
                else{Files.deleteIfExists(directory(p.level().getServer()).resolve(ref+".opusframes"));push(p,"Не удалось отправить голосовое");}
            }catch(IOException e){push(p,"Не удалось сохранить запись");}
        }))push(p,"Передача занята: повторите запись после её завершения");
    }

    static void end(MinecraftServer server,UUID id,String reason){
        Call c=CALLS.remove(id);if(c==null)return;
        CALLS.remove(c.caller);CALLS.remove(c.callee);
        for(UUID person:List.of(c.caller,c.callee)){PhoneVoice.stop(person);var p=server.getPlayerList().getPlayer(person);if(p!=null){PhoneAlerts.stop(p);push(p,reason);}}
    }
    static void disconnect(MinecraftServer server,UUID id){PhoneTransfers.cancel(id);end(server,id,"Абонент отключился");RECORDINGS.remove(id);LAST_DIAL.remove(id);PhoneVoice.stop(id);}
    static void tick(MinecraftServer server){
        long now=System.currentTimeMillis();
        for(var c:new HashSet<>(CALLS.values())){
            var a=server.getPlayerList().getPlayer(c.caller);var b=server.getPlayerList().getPlayer(c.callee);
            if(a==null||b==null||!PhoneService.holding(a)||(c.active?!PhoneService.holding(b):PhoneAlerts.phone(b).isEmpty())||!PhoneVoice.ready(c.caller)||!PhoneVoice.ready(c.callee))end(server,c.caller,"Связь прервана");
            else if(c.active&&PhoneVoice.backend!=null){int quality=Math.min(CellularNetwork.bars(a),CellularNetwork.bars(b));PhoneVoice.backend.signal(c.caller,quality);PhoneVoice.backend.signal(c.callee,quality);}
            else if(!c.active&&now-c.started>30_000)end(server,c.caller,"Нет ответа");
            else if(!c.active&&server.overworld().getGameTime()%60==0)PhoneAlerts.ring(b);
        }
        for(UUID id:List.copyOf(RECORDINGS.keySet())){
            var p=server.getPlayerList().getPlayer(id);
            if(p==null||!PhoneService.holding(p)){RECORDINGS.remove(id);PhoneVoice.stop(id);}
            else if(now-RECORDINGS.get(id).started>=30_000)finish(p);
        }
        if(server.overworld().getGameTime()%20==0)for(var p:server.getPlayerList().getPlayers())if(PhoneService.holding(p))push(p,"");
    }
    static void clear(){CALLS.clear();RECORDINGS.clear();LAST_DIAL.clear();var b=PhoneVoice.backend;if(b!=null)b.clear();}
    private PhoneComms(){}
}
