package com.createfly.vaporworks;
import java.util.*;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
/** Same-server rooms, privacy-filtered hands, bots and disconnect cleanup. */
public final class PhoneDurak {
    public record Room(String id,String name,int players){}
    public record State(List<Room> rooms,PhoneDurakGame.View game,String error){}
    private static final Map<String,PhoneDurakGame> ROOMS=new LinkedHashMap<>();
    private static final Map<UUID,String> MEMBERS=new HashMap<>();
    private static final Map<UUID,Long> WATCHERS=new HashMap<>();
    private static long timer;
    public static void clear(){ROOMS.clear();MEMBERS.clear();WATCHERS.clear();timer=0;}
    public static void disconnect(UUID id){leave(id);WATCHERS.remove(id);}
    private static void leave(UUID uuid){String id=uuid.toString(),room=MEMBERS.remove(uuid);var game=ROOMS.get(room);if(game==null)return;int seat=game.seat(id);if(seat>=0){if(game.started){game.seats.get(seat).bot=true;game.revision++;}else{game.seats.remove(seat);game.revision++;}}
        if(game.owner.equals(id)&&!game.started||game.seats.stream().allMatch(s->s.bot))remove(game.id);
    }
    private static void remove(String id){ROOMS.remove(id);MEMBERS.entrySet().removeIf(e->e.getValue().equals(id));}
    public static void handle(ServerPlayer p,String op,String target,int value){String error="";String actor=p.getUUID().toString();WATCHERS.put(p.getUUID(),System.currentTimeMillis());var game=ROOMS.get(MEMBERS.get(p.getUUID()));
        switch(op){
            case "list" -> {}
            case "create" -> {if(game!=null){error="Сначала выйдите из текущего стола";break;}if(ROOMS.size()>=64){error="Все столы заняты";break;}String id=UUID.randomUUID().toString();game=new PhoneDurakGame(id,actor,p.getPlainTextName());ROOMS.put(id,game);MEMBERS.put(p.getUUID(),id);if(value>0){for(int i=0;i<Math.clamp(value,1,5);i++)game.bot();game.start(actor,new Random());}}
            case "join" -> {var next=ROOMS.get(target);if(game!=null||next==null||!next.join(actor,p.getPlainTextName()))error="Нельзя присоединиться к столу";else MEMBERS.put(p.getUUID(),next.id);}
            case "leave" -> leave(p.getUUID());
            case "bot" -> {if(game==null||!game.owner.equals(actor)||!game.bot())error="Нельзя добавить бота";}
            case "start" -> {if(game==null||!game.start(actor,new Random()))error="Для начала нужны хотя бы два игрока";}
            case "play" -> {int card=value%64,slot=value/64;if(value<0||game==null||!game.play(actor,card,slot))error="Этой картой сейчас ходить нельзя";}
            case "take" -> {if(game==null||!game.take(actor))error="Сейчас нельзя взять карты";}
            case "end" -> {if(game==null||!game.end(actor))error="Сначала нужно отбить карты или взять";}
            default -> error="Неизвестное действие";
        }
        send(p,error);
        for(var other:p.level().getServer().getPlayerList().getPlayers())if(other!=p&&WATCHERS.containsKey(other.getUUID()))send(other,"");
    }
    public static void tick(MinecraftServer server){if(++timer%16!=0)return;long now=System.currentTimeMillis();WATCHERS.entrySet().removeIf(e->now-e.getValue()>15000);
        for(var game:List.copyOf(ROOMS.values()))game.botStep(now);
        for(var p:server.getPlayerList().getPlayers())if(WATCHERS.containsKey(p.getUUID()))send(p,"");
    }
    private static void send(ServerPlayer p,String error){if(!ServerPlayNetworking.canSend(p,PhonePayload.Cards.TYPE))return;var game=ROOMS.get(MEMBERS.get(p.getUUID()));var rooms=ROOMS.values().stream().filter(g->!g.started&&g.seats.size()<6).map(g->new Room(g.id,g.seats.getFirst().name+" · Стол",g.seats.size())).toList();ServerPlayNetworking.send(p,new PhonePayload.Cards(new State(rooms,game==null?null:game.view(p.getUUID().toString()),error)));}
    private PhoneDurak(){}
}
