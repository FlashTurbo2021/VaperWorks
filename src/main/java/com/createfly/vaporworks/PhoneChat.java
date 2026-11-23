package com.createfly.vaporworks;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import java.util.*;
import static com.createfly.vaporworks.PhoneData.*;

/** Persistent groups and paged history. Retention is independent of network page size. */
public final class PhoneChat {
    static final Codec<Group> GROUP_CODEC=Codec.STRING.xmap(s->JSON.fromJson(s,Group.class),JSON::toJson);
    private static final AttachmentType<Map<String,Group>> GROUPS=AttachmentRegistry.<Map<String,Group>>builder()
        .persistent(Codec.unboundedMap(Codec.STRING,GROUP_CODEC)).buildAndRegister(Identifier.fromNamespaceAndPath(Vaporworks.ID,"phone_groups"));
    private record Sent(long time,String text){}
    private static final Map<UUID,ArrayDeque<Sent>> RECENT=new HashMap<>();
    public static void init(){}
    public static void clear(){RECENT.clear();}
    private static Map<String,Group> groups(ServerPlayer p){return p.level().getServer().overworld().getAttachedOrElse(GROUPS,Map.of());}
    static Group inspectGroup(ServerPlayer p,String id){return groups(p).get(id);}
    public static Group group(ServerPlayer p,String id){var g=groups(p).get(id);return g!=null&&g.members().contains(p.getUUID().toString())?g:null;}
    public static boolean canSend(ServerPlayer p,String target){return PhoneSupport.canRead(p,target)||(group(p,target)!=null&&group(p,target).canPost(p.getUUID().toString()))||(!target.equals(p.getUUID().toString())&&PhoneService.accounts(p).containsKey(target));}
    public static List<Contact> contacts(ServerPlayer p){return groups(p).values().stream().filter(g->g.members().contains(p.getUUID().toString())).map(g->new Contact(g.id(),(g.channel()?"Канал · ":"Группа · ")+g.name(),false)).toList();}
    public static String flood(UUID id,String text,long now){
        var queue=RECENT.computeIfAbsent(id,k->new ArrayDeque<>());while(!queue.isEmpty()&&now-queue.peekFirst().time()>15000)queue.removeFirst();
        String normalized=text.strip().replaceAll("\\s+"," ").toLowerCase(Locale.ROOT);
        if(!queue.isEmpty()&&now-queue.peekLast().time()<800)return "Слишком быстро. Подождите секунду";
        if(queue.size()>=7)return "Слишком много сообщений. Подождите несколько секунд";
        if(queue.stream().anyMatch(m->m.text().equals(normalized)))return "Не повторяйте одинаковые сообщения";
        queue.addLast(new Sent(now,normalized));return "";
    }
    public static List<Message> dialog(List<Message> source,String self,String target){return source.stream().filter(m->m.to().equals(target)||(m.to().equals(self)&&m.from().equals(target))).toList();}
    public static List<Message> page(List<Message> all,String cursor){
        int end=all.size();if(!cursor.isEmpty())for(int i=0;i<all.size();i++)if(cursor.equals(cursor(all.get(i)))){end=i;break;}
        return List.copyOf(all.subList(Math.max(0,end-40),end));
    }
    public static String cursor(Message m){return m.time()+":"+m.from();}
    public static void history(ServerPlayer p,String target,String cursor){
        if(PhoneSupport.target(target)){PhoneSupport.history(p,target,cursor);return;}
        if(group(p,target)==null&&!canSend(p,target))return;var account=PhoneService.accounts(p).get(p.getUUID().toString());if(account==null)return;
        var all=dialog(account.messages(),p.getUUID().toString(),target);var list=page(all,cursor);
        boolean more=!list.isEmpty()&&!all.isEmpty()&&!list.getFirst().equals(all.getFirst());
        ServerPlayNetworking.send(p,new PhonePayload.History(target,list,more,group(p,target)));
    }
    public static String create(ServerPlayer p,String name,String encoded){
        return create(p,name,encoded,false);
    }
    public static String create(ServerPlayer p,String name,String encoded,boolean channel){
        name=name.strip();if(name.isEmpty()||name.length()>40||name.codePoints().anyMatch(Character::isISOControl))return "Название группы: от 1 до 40 символов";
        var map=PhoneService.accounts(p);var members=new LinkedHashSet<String>();members.add(p.getUUID().toString());
        for(String id:encoded.split(","))if(map.containsKey(id))members.add(id);
        if(!channel&&members.size()<2)return "Выберите хотя бы одного участника";
        var id=UUID.randomUUID().toString();var next=new HashMap<>(groups(p));next.put(id,new Group(id,name,p.getUUID().toString(),List.copyOf(members),channel,List.of()));
        p.level().getServer().overworld().setAttached(GROUPS,Map.copyOf(next));notifyMembers(p,members,map,"Вас добавили в "+(channel?"канал":"группу")+" «"+name+"»");return channel?"Канал создан":"Группа создана";
    }
    public static String leave(ServerPlayer p,String target){
        var g=group(p,target);if(g==null)return "Группа недоступна";var members=new ArrayList<>(g.members());members.remove(p.getUUID().toString());
        if(g.channel()&&g.owner().equals(p.getUUID().toString())&&!members.isEmpty())return "Владелец не может покинуть канал с подписчиками";
        var next=new HashMap<>(groups(p));if(members.isEmpty())next.remove(target);else next.put(target,new Group(g.id(),g.name(),g.owner().equals(p.getUUID().toString())?members.getFirst():g.owner(),members,g.channel(),g.admins()));
        p.level().getServer().overworld().setAttached(GROUPS,Map.copyOf(next));return "Вы вышли из группы";
    }
    public static String admin(ServerPlayer p,String target,String member,boolean enabled){
        var g=group(p,target);String self=p.getUUID().toString();
        if(g==null||!g.channel()||!g.owner().equals(self))return "Только владелец управляет администраторами";
        if(member.equals(self)||!g.members().contains(member))return "Выберите подписчика канала";
        var admins=new ArrayList<>(g.admins());admins.remove(member);if(enabled)admins.add(member);
        var next=new HashMap<>(groups(p));next.put(target,new Group(g.id(),g.name(),g.owner(),g.members(),true,admins));
        p.level().getServer().overworld().setAttached(GROUPS,Map.copyOf(next));
        notifyMembers(p,g.members(),PhoneService.accounts(p),"Права канала обновлены");
        for(String id:g.members()){var online=p.level().getServer().getPlayerList().getPlayer(UUID.fromString(id));if(online!=null&&online.connection!=null)history(online,target,"");}
        return enabled?"Администратор назначен":"Администратор снят";
    }
    public static boolean deliver(ServerPlayer p,String target,String kind,String ref,int duration,String body,long now){
        if(PhoneSupport.target(target))return PhoneSupport.deliver(p,target,kind,ref,duration,body,now);
        var map=PhoneService.accounts(p);String self=p.getUUID().toString();var me=map.get(self);if(me==null||!canSend(p,target))return false;
        var g=group(p,target);var recipient=map.get(target);String title=g!=null?g.name():recipient.name();
        var message=new Message(self,me.name(),target,title,body,now,kind,ref,duration);
        var members=g!=null?g.members():List.of(self,target);for(String id:members){var a=map.get(id);if(a!=null)map.put(id,a.append(message));}
        PhoneService.save(p,map);notifyMembers(p,members,map,"Новое сообщение");return true;
    }
    private static void notifyMembers(ServerPlayer p,Collection<String> ids,Map<String,Account> map,String status){
        for(String id:ids){var other=p.level().getServer().getPlayerList().getPlayer(UUID.fromString(id));if(other==null)continue;
            if(other!=p)PhoneAlerts.notification(other);if(PhoneService.holding(other))PhoneService.send(other,map,false,status,-1,-1,-1,0);
        }
    }
    private PhoneChat(){}
}
