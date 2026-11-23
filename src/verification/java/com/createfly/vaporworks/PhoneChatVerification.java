package com.createfly.vaporworks;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import java.util.*;
import static com.createfly.vaporworks.PhoneData.*;
final class PhoneChatVerification {
    static int checks;
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);checks++;}
    static ServerPlayer player(MinecraftServer server,String name){var p=new ServerPlayer(server,server.overworld(),new GameProfile(UUID.randomUUID(),name),ClientInformation.createDefault());p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Vaporworks.BIG_SAMSUNG_PHONE));((PhoneItem)p.getMainHandItem().getItem()).setStoredEnergy(p.getMainHandItem(),PhoneItem.CAPACITY);PhoneService.open(p);return p;}
    static int run(MinecraftServer server){
        var a=player(server,"GroupAlice");var b=player(server,"GroupBob");var c=player(server,"GroupCarol");var outsider=player(server,"GroupOutsider");
        String ai=a.getUUID().toString(),bi=b.getUUID().toString(),ci=c.getUUID().toString();
        check(PhoneChat.create(a,"Тестовая группа",bi+","+ci).equals("Группа создана"),"Group created with several members");
        var contacts=PhoneChat.contacts(a);check(contacts.size()==1,"Group listed for creator");String id=contacts.getFirst().id();
        check(PhoneChat.group(b,id).members().size()==3,"Offline invited members have group access");
        check(PhoneChat.group(outsider,id)==null&&!PhoneChat.canSend(outsider,id),"Guessed group UUID grants no access");
        check(!PhoneChat.deliver(outsider,id,"text","",0,"forged",1),"Nonmember cannot inject group message");
        check(PhoneChat.deliver(a,id,"text","",0,"Привет группе",2),"Group text delivered");
        check(PhoneChat.deliver(b,id,"photo",UUID.randomUUID().toString(),0,"Фотография",3),"Photo delivered to group");
        check(PhoneChat.deliver(c,id,"voice",UUID.randomUUID().toString(),5,"Голосовое",4),"Voice note delivered to group");
        for(var p:List.of(a,b,c))check(PhoneService.accounts(p).get(p.getUUID().toString()).messages().size()==3,"Every member receives one copy");
        check(PhoneService.accounts(outsider).get(outsider.getUUID().toString()).messages().isEmpty(),"No group content leaks to outsider");
        var group=PhoneChat.group(a,id);var encoded=PhoneChat.GROUP_CODEC.encodeStart(JsonOps.INSTANCE,group).getOrThrow();check(PhoneChat.GROUP_CODEC.parse(JsonOps.INSTANCE,encoded).getOrThrow().equals(group),"Group membership persists through codec");
        for(int i=0;i<125;i++)PhoneChat.deliver(a,id,"text","",0,"Message "+i,100+i);
        var all=PhoneData.dialog(PhoneService.accounts(b).get(bi).messages(),bi,id);check(all.size()==128,"More than 60 messages retained");
        String cursor="";int count=0;var seen=new HashSet<Message>();while(true){var page=PhoneChat.page(all,cursor);if(page.isEmpty())break;check(page.size()<=40,"Network page bounded");for(var m:page)check(seen.add(m),"No duplicated history on paging");count+=page.size();cursor=PhoneChat.cursor(page.getFirst());}
        check(count==128,"Every old message reachable by paging");
        var account=PhoneService.accounts(b).get(bi);var saved=ACCOUNT_CODEC.encodeStart(JsonOps.INSTANCE,account).getOrThrow();check(ACCOUNT_CODEC.parse(JsonOps.INSTANCE,saved).getOrThrow().messages().size()==128,"Full history survives save/load");
        var rate=UUID.randomUUID();check(PhoneChat.flood(rate,"hello",100000).isEmpty(),"First message accepted");check(!PhoneChat.flood(rate,"next",100100).isEmpty(),"Burst rejected");check(!PhoneChat.flood(rate," HELLO ",102000).isEmpty(),"Repeated normalized text rejected");
        for(int i=0;i<6;i++)check(PhoneChat.flood(rate,"unique "+i,102000+i*1000).isEmpty(),"Normal unique message accepted");
        check(!PhoneChat.flood(rate,"eighth",109000).isEmpty(),"Flood burst cap");check(PhoneChat.flood(rate,"hello",130000).isEmpty(),"Cooldown restores sending without lifetime cap");
        check(PhoneChat.leave(a,id).equals("Вы вышли из группы"),"Creator can leave");check(PhoneChat.group(a,id)==null,"Former member loses access");check(PhoneChat.group(b,id).owner().equals(bi),"Ownership passes to remaining member");
        int before=PhoneService.accounts(a).get(ai).messages().size();PhoneChat.deliver(b,id,"text","",0,"After leave",300000);check(PhoneService.accounts(a).get(ai).messages().size()==before,"Former member receives no new messages");
        check(PhoneChat.create(a,"",bi).contains("Название"),"Empty group title rejected");
        var buf=new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(),server.registryAccess());try{var packet=new PhonePayload.History(id,PhoneChat.page(all,""),true,group);PhonePayload.History.CODEC.encode(buf,packet);check(PhonePayload.History.CODEC.decode(buf).equals(packet),"Paged history/group network roundtrip");}finally{buf.release();}
        check(PhoneChat.create(a,"Новости",bi+","+ci,true).equals("Канал создан"),"Channel creation");
        String channel=PhoneChat.contacts(a).stream().filter(v->v.name().equals("Канал · Новости")).findFirst().orElseThrow().id();
        check(PhoneChat.group(b,channel)!=null&&!PhoneChat.canSend(b,channel),"Subscriber can read but cannot post");
        for(String kind:List.of("text","photo","voice","round"))check(!PhoneChat.deliver(b,channel,kind,"",0,"forged",400000),"Subscriber cannot publish "+kind);
        check(PhoneChat.deliver(a,channel,"text","",0,"Owner post",400001),"Owner publishes");
        check(PhoneService.accounts(b).get(bi).messages().stream().anyMatch(m->m.to().equals(channel)),"Offline subscriber receives post");
        check(PhoneChat.admin(b,channel,bi,true).startsWith("Только"),"Subscriber cannot self promote");
        check(PhoneChat.admin(outsider,channel,bi,true).startsWith("Только"),"Outsider cannot promote");
        PhoneChat.admin(a,channel,bi,true);check(PhoneChat.canSend(b,channel),"Owner grants posting rights");
        for(String kind:List.of("text","photo","voice","round"))check(PhoneChat.deliver(b,channel,kind,"",0,"Admin post",400002),"Admin publishes "+kind);
        check(PhoneChat.admin(b,channel,ci,true).startsWith("Только"),"Admin cannot promote another subscriber");
        PhoneChat.admin(a,channel,bi,false);check(!PhoneChat.canSend(b,channel),"Revocation immediately removes posting rights");
        PhoneChat.admin(a,channel,ci,true);var ch=PhoneChat.group(a,channel);
        check(PhoneChat.GROUP_CODEC.parse(JsonOps.INSTANCE,PhoneChat.GROUP_CODEC.encodeStart(JsonOps.INSTANCE,ch).getOrThrow()).getOrThrow().equals(ch),"Channel and admin roles survive persistence");
        var legacy=PhoneChat.GROUP_CODEC.parse(JsonOps.INSTANCE,new com.google.gson.JsonPrimitive("{\"id\":\"legacy\",\"name\":\"Old\",\"owner\":\"a\",\"members\":[\"a\",\"b\"]}")).getOrThrow();
        check(!legacy.channel()&&legacy.admins().isEmpty()&&legacy.canPost("b"),"Old groups retain posting rights");
        PhoneChat.leave(c,channel);check(!PhoneChat.group(a,channel).admins().contains(ci),"Leaving removes admin role");
        check(PhoneChat.leave(a,channel).contains("Владелец"),"Owner cannot accidentally abandon populated channel");
        check(!PhoneChat.canSend(outsider,channel),"Outsider denied channel access");
        return checks;
    }
}
