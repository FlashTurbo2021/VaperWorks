package com.createfly.vaporworks;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import java.util.*;
import static com.createfly.vaporworks.PhoneData.*;

/** Shared support inbox. Access is checked on every history, reply and status change. */
public final class PhoneSupport {
    public static final String PREFIX="support:";
    public record Ticket(String owner,String name,boolean closed,List<Message> messages) {
        public Ticket { messages=List.copyOf(messages); }
    }
    static final Codec<Ticket> CODEC=Codec.STRING.xmap(s->JSON.fromJson(s,Ticket.class),JSON::toJson);
    private static final AttachmentType<Map<String,Ticket>> TICKETS=AttachmentRegistry.<Map<String,Ticket>>builder()
        .persistent(Codec.unboundedMap(Codec.STRING,CODEC)).buildAndRegister(Identifier.fromNamespaceAndPath(Vaporworks.ID,"phone_support"));
    public static void init(){}
    public static boolean target(String id){return id.startsWith(PREFIX);}
    static boolean allowed(ServerPlayer p){return PhoneSpyPermission.allowed(p,"vaporworks.phone.support");}
    private static Map<String,Ticket> tickets(ServerPlayer p){return p.level().getServer().overworld().getAttachedOrElse(TICKETS,Map.of());}
    static boolean canRead(ServerPlayer p,String target){
        if(!target(target))return false;String owner=target.substring(PREFIX.length());
        try{UUID.fromString(owner);}catch(IllegalArgumentException e){return false;}
        return owner.equals(p.getUUID().toString())||allowed(p);
    }
    static List<Contact> contacts(ServerPlayer p){
        String self=p.getUUID().toString();var map=tickets(p);var own=map.get(self);var list=new ArrayList<Contact>();
        list.add(new Contact(PREFIX+self,"Поддержка · "+(own!=null&&own.closed()?"Закрыто":"Открыто"),false));
        if(allowed(p))map.values().stream().filter(t->!t.owner().equals(self)).sorted(Comparator.comparing(Ticket::closed).thenComparing(Comparator.comparingLong((Ticket t)->t.messages().isEmpty()?0:t.messages().getLast().time()).reversed())).forEach(t->list.add(new Contact(PREFIX+t.owner(),"Поддержка · "+t.name()+" · "+(t.closed()?"Закрыто":"Открыто"),false)));
        return list;
    }
    static List<Message> read(ServerPlayer p,String target){if(!canRead(p,target))return List.of();var t=tickets(p).get(target.substring(PREFIX.length()));return t==null?List.of():t.messages();}
    static boolean ownsMedia(ServerPlayer p,String kind,String ref){return tickets(p).values().stream().filter(t->t.owner().equals(p.getUUID().toString())||allowed(p)).flatMap(t->t.messages().stream()).anyMatch(m->m.mediaKind().equals(kind)&&Objects.equals(m.ref(),ref));}
    static void history(ServerPlayer p,String target,String cursor){
        if(!canRead(p,target)||p.connection==null)return;
        var all=read(p,target);var page=PhoneChat.page(all,cursor);
        ServerPlayNetworking.send(p,new PhonePayload.History(target,page,!page.isEmpty()&&!page.getFirst().equals(all.getFirst()),null));
    }
    static boolean deliver(ServerPlayer p,String target,String kind,String ref,int duration,String body,long now){
        if(!canRead(p,target))return false;
        String owner=target.substring(PREFIX.length()),self=p.getUUID().toString();var map=new HashMap<>(tickets(p));var t=map.get(owner);
        if(t==null&&!owner.equals(self))return false;
        if(t==null)t=new Ticket(owner,p.getPlainTextName(),false,List.of());
        var messages=new ArrayList<>(t.messages());messages.add(new Message(self,p.getPlainTextName(),target,"Поддержка",body,now,kind,ref,duration));
        map.put(owner,new Ticket(owner,owner.equals(self)?p.getPlainTextName():t.name(),false,messages));p.level().getServer().overworld().setAttached(TICKETS,Map.copyOf(map));
        notify(p,owner,target,owner.equals(self)?"Новое обращение от "+p.getPlainTextName():"Ответ администрации");return true;
    }
    static void close(ServerPlayer p,String target,boolean closed){
        if(!allowed(p)||!canRead(p,target))return;String owner=target.substring(PREFIX.length());var map=new HashMap<>(tickets(p));var t=map.get(owner);if(t==null)return;
        var messages=new ArrayList<>(t.messages());messages.add(new Message(p.getUUID().toString(),p.getPlainTextName(),target,"Поддержка",closed?"Обращение закрыто":"Обращение открыто",System.currentTimeMillis()));
        map.put(owner,new Ticket(owner,t.name(),closed,messages));p.level().getServer().overworld().setAttached(TICKETS,Map.copyOf(map));notify(p,owner,target,closed?"Обращение закрыто":"Обращение открыто");
    }
    private static void notify(ServerPlayer sender,String owner,String target,String status){
        var accounts=PhoneService.accounts(sender);
        for(var recipient:sender.level().getServer().getPlayerList().getPlayers()){
            if(!recipient.getUUID().toString().equals(owner)&&!allowed(recipient))continue;
            if(recipient!=sender){PhoneAlerts.notification(recipient);recipient.sendSystemMessage(Component.literal("[Макс · Поддержка] "+status));}
            if(PhoneService.activeSession(recipient)){PhoneService.send(recipient,accounts,false,recipient==sender?"":status,-1,-1,-1,0);history(recipient,target,"");}
        }
    }
    private PhoneSupport(){}
}
