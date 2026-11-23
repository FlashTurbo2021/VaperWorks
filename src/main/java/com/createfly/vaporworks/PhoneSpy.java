package com.createfly.vaporworks;

import java.util.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import static com.createfly.vaporworks.PhoneData.*;

/** Read-only, permission-gated history inspection with short, visible viewing leases. */
public final class PhoneSpy {
    public record State(boolean allowed,boolean watched,String owner,String target,List<Contact> owners,List<Contact> chats,List<Message> messages,boolean more) {}
    private record View(String owner,String target,long until,Set<String> participants) {}
    private static final Map<UUID,View> VIEWS=new HashMap<>();
    public static boolean allowed(ServerPlayer p){return PhoneSpyPermission.allowed(p);}
    static List<Contact> owners(Map<String,Account> accounts){return accounts.entrySet().stream().map(e->new Contact(e.getKey(),e.getValue().name(),false)).sorted(Comparator.comparing(Contact::name)).toList();}
    static List<Contact> chats(Map<String,Account> accounts,String owner){
        var a=accounts.get(owner);if(a==null)return List.of();var result=new LinkedHashMap<String,Contact>();
        for(var m:a.messages()){
            String id=m.to().equals(owner)?m.from():m.to();String name=m.to().equals(owner)?m.fromName():m.toName();
            if(!id.equals(owner))result.put(id,new Contact(id,name,false));
        }
        return List.copyOf(result.values());
    }
    static Set<String> participants(String owner,String target,List<Message> messages){
        var ids=new HashSet<String>();ids.add(owner);ids.add(target);for(var m:messages)ids.add(m.from());return Set.copyOf(ids);
    }
    static List<Message> read(Map<String,Account> accounts,String owner,String target){var a=accounts.get(owner);return a==null?List.of():PhoneData.dialog(a.messages(),owner,target);}
    static boolean watched(UUID id){return VIEWS.values().stream().anyMatch(v->v.participants().contains(id.toString()));}
    private static void send(ServerPlayer p,State state){if(p.connection!=null&&ServerPlayNetworking.canSend(p,PhonePayload.Spy.TYPE))ServerPlayNetworking.send(p,new PhonePayload.Spy(state));}
    static void status(ServerPlayer p){boolean permission=allowed(p);if(!permission)stop(p.getUUID());send(p,new State(permission,watched(p.getUUID()),"","",List.of(),List.of(),List.of(),false));}
    static void request(ServerPlayer p,String owner,String target,String cursor,long now){
        stop(p.getUUID());
        if(!allowed(p)||!PhoneService.activeSession(p)){status(p);notifyParticipants(p.level().getServer());return;}
        var accounts=PhoneService.accounts(p);var owners=owners(accounts);var chats=chats(accounts,owner);
        if(!accounts.containsKey(owner)){send(p,new State(true,watched(p.getUUID()),"list","",owners,List.of(),List.of(),false));return;}
        if(chats.stream().noneMatch(c->c.id().equals(target))){send(p,new State(true,watched(p.getUUID()),owner,"",owners,chats,List.of(),false));return;}
        var all=read(accounts,owner,target);var page=PhoneChat.page(all,cursor);
        var members=new HashSet<>(participants(owner,target,all));var group=PhoneChat.inspectGroup(p,target);if(group!=null)members.addAll(group.members());
        VIEWS.put(p.getUUID(),new View(owner,target,now+3500,Set.copyOf(members)));
        send(p,new State(true,watched(p.getUUID()),owner,target,owners,chats,page,!page.isEmpty()&&!all.isEmpty()&&!page.getFirst().equals(all.getFirst())));
        notifyParticipants(p.level().getServer());
    }
    static void older(ServerPlayer p,String cursor,long now){var view=VIEWS.get(p.getUUID());if(view!=null)request(p,view.owner(),view.target(),cursor,now);}
    static void stop(UUID id){VIEWS.remove(id);}
    static void clear(){VIEWS.clear();}
    static void tick(MinecraftServer server){
        long now=System.currentTimeMillis();boolean changed=VIEWS.entrySet().removeIf(e->{var p=server.getPlayerList().getPlayer(e.getKey());return p==null||e.getValue().until()<now||!PhoneService.activeSession(p)||!allowed(p);});
        if(changed)notifyParticipants(server);
    }
    static void notifyParticipants(MinecraftServer server){for(var p:server.getPlayerList().getPlayers())if(PhoneService.activeSession(p))status(p);}
    private PhoneSpy(){}
}
