package com.createfly.vaporworks;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import java.util.*;
import static com.createfly.vaporworks.PhoneData.*;

public final class PhoneService {
    private static final AttachmentType<Map<String, Account>> ACCOUNTS = AttachmentRegistry.<Map<String, Account>>builder()
        .persistent(Codec.unboundedMap(Codec.STRING, ACCOUNT_CODEC))
        .buildAndRegister(Identifier.fromNamespaceAndPath(Vaporworks.ID, "phone_accounts"));
    private record Session(ItemStack phone, long heartbeat) {}
    private static final Map<UUID,Session> SESSIONS=new HashMap<>();
    private static final Map<UUID, Long> LAST_ACTION = new HashMap<>();
    private static final Map<UUID, Long> LAST_SYNC = new HashMap<>();
    private static final Map<UUID, Long> LAST_VPN = new HashMap<>();
    private static final Map<UUID, Long> LAST_SPIN = new HashMap<>();
    private static final Map<UUID, Long> LAST_CHAT = new HashMap<>();
    public static final List<Offer> OFFERS=List.of();
    public static void init() {
        PhoneChat.init(); PhoneSupport.init();
        PhoneEconomyConfig.load();
        ElytraSubscription.init();
        PhoneDiscs.init();
        PhoneDiscUploads.init(); PhoneRounds.init();
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
            for(var p:server.getPlayerList().getPlayers()) tickPhone(p,server.overworld().getGameTime());
            PhoneLootboxes.tick(server); PhoneDurak.tick(server);
            PhoneComms.tick(server);
            PhoneSpy.tick(server);
            PhoneDiscUploads.tick(server); PhoneRounds.tick(server); PhoneTransfers.tick(server);
        });
        PayloadTypeRegistry.clientboundPlay().register(PhonePayload.Spy.TYPE,PhonePayload.Spy.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PhonePayload.History.TYPE,PhonePayload.History.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PhonePayload.Alert.TYPE,PhonePayload.Alert.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PhonePayload.Comms.TYPE,PhonePayload.Comms.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(PhonePayload.Action.TYPE, PhonePayload.Action.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PhonePayload.State.TYPE, PhonePayload.State.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PhonePayload.Navigation.TYPE,PhonePayload.Navigation.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PhonePayload.Cards.TYPE,PhonePayload.Cards.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(PhonePayload.Action.TYPE, (p,c) ->
            c.server().execute(() -> handle(c.player(), p)));
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
            CellularNetwork.clear(); PhoneTransfers.clear(); PhoneDurak.clear(); PhoneSpy.clear(); PhoneDiscUploads.clear(); PhoneRounds.clear(); PhoneComms.clear(); PhoneChat.clear(); SESSIONS.clear(); LAST_ACTION.clear(); LAST_SYNC.clear(); LAST_CHAT.clear(); LAST_SPIN.clear(); LAST_VPN.clear();
        });
        ServerPlayConnectionEvents.DISCONNECT.register((h,s) -> {
            CellularNetwork.forget(h.player.getUUID()); PhoneTransfers.cancel(h.player.getUUID()); PhoneDurak.disconnect(h.player.getUUID()); PhoneSpy.stop(h.player.getUUID()); PhoneSpy.notifyParticipants(s); PhoneDiscUploads.cancel(h.player.getUUID()); PhoneRounds.cancel(h.player.getUUID()); PhoneComms.disconnect(s,h.player.getUUID()); SESSIONS.remove(h.player.getUUID()); LAST_ACTION.remove(h.player.getUUID()); LAST_SYNC.remove(h.player.getUUID()); LAST_CHAT.remove(h.player.getUUID()); LAST_SPIN.remove(h.player.getUUID()); LAST_VPN.remove(h.player.getUUID());
        });
    }
    private static MinecraftServer server(ServerPlayer p) { return p.level().getServer(); }
    static Map<String, Account> accounts(ServerPlayer p) {
        return new HashMap<>(server(p).overworld().getAttachedOrElse(ACCOUNTS, Map.of()));
    }
    private static Account ensure(Map<String, Account> map, ServerPlayer p) {
        String id=p.getUUID().toString(), name=p.getPlainTextName();
        Account a=map.get(id);
        if (a==null) a=new Account(name, START_COINS, -1, List.of());
        else if (!a.name().equals(name)) a=new Account(name, a.coins(), a.daily(), a.messages());
        map.put(id,a); return a;
    }
    static void save(ServerPlayer p, Map<String, Account> map) {
        server(p).overworld().setAttached(ACCOUNTS, Map.copyOf(map));
    }
    static ItemStack heldPhone(ServerPlayer p) {
        return p.getMainHandItem().getItem() instanceof PhoneItem ? p.getMainHandItem():p.getOffhandItem();
    }
    static void tickPhone(ServerPlayer p,long tick) {
        Session session=SESSIONS.get(p.getUUID());
        if(session==null)return;
        if(!holding(p) || heldPhone(p)!=session.phone() || tick-session.heartbeat()>100) {
            SESSIONS.remove(p.getUUID());return;
        }
        ((PhoneItem)session.phone().getItem()).tryUseEnergy(session.phone(),PhoneItem.USAGE_PER_TICK);
    }
    static boolean activeSession(ServerPlayer p) {
        Session session=SESSIONS.get(p.getUUID());
        return session!=null&&holding(p)&&heldPhone(p)==session.phone();
    }
    public static boolean holding(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && PhoneItem.charge(heldPhone(p))>=PhoneItem.USAGE_PER_TICK && (p.getMainHandItem().getItem() instanceof PhoneItem
            || p.getOffhandItem().getItem() instanceof PhoneItem);
    }
    public static void open(ServerPlayer p) {
        if (!holding(p)) return;
        SESSIONS.put(p.getUUID(),new Session(heldPhone(p),server(p).overworld().getGameTime()));
        var map=accounts(p); ensure(map,p); save(p,map);
        send(p,map,true,PhoneBoot.bricked(heldPhone(p))?"vpn:brick":"",-1,-1,-1,0); PhoneSpy.status(p); PhoneComms.push(p,"");
    }
    static void send(ServerPlayer p, Map<String, Account> map, boolean open, String status,
                             int a, int b, int c, long spin) {
        if (p.connection == null || !ServerPlayNetworking.canSend(p, PhonePayload.State.TYPE)) return;
        Account me=map.get(p.getUUID().toString()); if(me==null) return;
        List<Contact> contacts=map.entrySet().stream().filter(e -> !e.getKey().equals(p.getUUID().toString()))
            .map(e -> new Contact(e.getKey(),e.getValue().name(),server(p).getPlayerList().getPlayer(UUID.fromString(e.getKey()))!=null))
            .sorted(Comparator.comparing(Contact::name)).toList();
        contacts=new ArrayList<>(contacts);contacts.addAll(PhoneChat.contacts(p));contacts.addAll(PhoneSupport.contacts(p));
        long seconds=Math.max(0, 86400-(System.currentTimeMillis()/1000-me.daily()));
        ServerPlayNetworking.send(p,new PhonePayload.State(new Snapshot(open,p.getUUID().toString(),me.coins(),
            me.daily()<0 ? 0 : seconds,contacts,me.messages().subList(Math.max(0,me.messages().size()-60),me.messages().size()),List.of(new Offer("phone_lootbox","",1,PhoneEconomyConfig.phoneLootboxPrice),new Offer("case_lootbox","",1,PhoneEconomyConfig.caseLootboxPrice),new Offer("boombox","",1,PhoneEconomyConfig.boomboxPrice),new Offer("boombox_skin","",1,PhoneEconomyConfig.boomboxSkinPrice)),status,a,b,c,spin,
            BuyerEconomy.balance(p.getUUID()),ElytraSubscription.price,ElytraSubscription.expires(p),
            ElytraSubscription.controlAvailable() && BuyerEconomy.available(),PhoneItem.charge(heldPhone(p)),PhoneItem.color(heldPhone(p)),PhoneItem.PAINT_PRICE,PhoneDiscs.price,PhoneDiscs.available(),PhoneAlerts.setting(heldPhone(p),"mode"),PhoneAlerts.setting(heldPhone(p),"ringtone"),PhoneAlerts.setting(heldPhone(p),"notification"),PhoneEconomyConfig.elytraMinutes)));
    }
    public static void handle(ServerPlayer p, PhonePayload.Action request) {
        if (!holding(p)) return;
        handle(p,request,System.currentTimeMillis());
    }
    static void handle(ServerPlayer p, PhonePayload.Action request, long now) {
        if (!holding(p)) return;
        UUID uuid=p.getUUID();
        if(request.action().equals("close")) {PhoneSpy.stop(uuid);PhoneSpy.notifyParticipants(server(p));PhoneDiscUploads.cancel(uuid);PhoneRounds.cancel(uuid);PhoneComms.disconnect(server(p),uuid);SESSIONS.remove(uuid);return;}
        Session session=SESSIONS.get(uuid);
        if(session==null || session.phone()!=heldPhone(p))return;
        SESSIONS.put(uuid,new Session(session.phone(),server(p).overworld().getGameTime()));
        if(request.action().equals("preferences")){
            try{var json=com.google.gson.JsonParser.parseString(request.target());if(json.isJsonObject()&&request.target().length()<=8192){net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,session.phone(),tag->tag.putString("phone_preferences",json.toString()));}}catch(RuntimeException ignored){}return;
        }
        if(PhoneBoot.bricked(session.phone())){var map=accounts(p);ensure(map,p);send(p,map,false,"vpn:brick",-1,-1,-1,0);return;}
        if(request.action().equals("spystop")){PhoneSpy.stop(uuid);PhoneSpy.notifyParticipants(server(p));return;}
        if(request.action().equals("disccancel")){PhoneDiscUploads.cancel(uuid);return;}
        if(request.action().equals("sync")) {
            if(now-LAST_SYNC.getOrDefault(uuid,0L)<150)return;
            LAST_SYNC.put(uuid,now);
        } else if(!request.action().equals("spin")&&!request.action().equals("daily")&&!request.action().equals("vpnconnect")) {
            if(now-LAST_ACTION.getOrDefault(uuid,0L)<150)return;
            LAST_ACTION.put(uuid,now);
        }
        if(PhoneComms.handle(p,request,now))return;
        var map=accounts(p); Account me=ensure(map,p); String id=uuid.toString();
        String status=""; int a=-1,b=-1,c=-1; long spin=0;
        switch(request.action()) {
            case "sync" -> {PhoneComms.push(p,"");PhoneSpy.status(p);}
            case "spy" -> {PhoneSpy.request(p,request.target(),request.text(),"",now);return;}
            case "spyolder" -> {PhoneSpy.older(p,request.text(),now);return;}
            case "supportclose" -> {PhoneSupport.close(p,request.target(),request.value()==1);return;}
            case "history" -> {PhoneChat.history(p,request.target(),request.text());return;}
            case "durak" -> {PhoneDurak.handle(p,request.target(),request.text(),request.value());return;}
            case "navigator" -> {PhoneNavigator.query(p,request.target(),request.text(),request.value());return;}
            case "groupcreate" -> {status=PhoneChat.create(p,request.text(),request.target());}
            case "channelcreate" -> {status=PhoneChat.create(p,request.text(),request.target(),true);}
            case "channeladmin" -> {status=PhoneChat.admin(p,request.target(),request.text(),request.value()==1);}
            case "groupleave" -> {status=PhoneChat.leave(p,request.target());}
            case "photo" -> {
                if(now-LAST_CHAT.getOrDefault(uuid,0L)<1000)return;
                int slot=request.value();if(slot<0||slot>=36)return;
                UUID picture=PhonePhotos.picture(p.getInventory().getItem(slot));
                if(picture==null)return;
                appendMedia(p,request.target(),"photo",picture.toString(),0,"Фотография",now);
                LAST_CHAT.put(uuid,now);return;
            }
            case "soundmode", "ringtone", "notification" -> {
                String key=request.action().equals("soundmode")?"mode":request.action();
                if(request.value()<0||request.value()>2)return;
                PhoneAlerts.stop(p);PhoneAlerts.setting(heldPhone(p),key,request.value());p.inventoryMenu.broadcastChanges();
                status="Настройки звука сохранены";
            }
            case "previewring" -> PhoneAlerts.ring(p);
            case "previewnotify" -> PhoneAlerts.notification(p);
            case "disc" -> { status=PhoneDiscs.record(p,request.value(),request.text(),request.target()); }
            case "boomboxcontrol" -> {status=BoomboxService.phone(p,request.target(),request.value(),request.text());}
            case "boombox" -> {status=BoomboxService.purchase(p);}
            case "lootbox" -> {status=PhoneLootboxes.purchase(p,request.target());}
            case "elytra" -> { status=ElytraSubscription.purchase(p,now); }
            case "vpnconnect" -> {
                if(now-LAST_VPN.getOrDefault(uuid,0L)<10000){status="vpn:retry";break;}
                LAST_VPN.put(uuid,now);
                if(PhoneBoot.bricks(p.getRandom().nextInt(1000))){PhoneBoot.brick(session.phone());p.inventoryMenu.broadcastChanges();status="vpn:brick";}else status="vpn:retry";
            }
            case "daily" -> {
                long seconds=now/1000;
                if(me.daily()<0 || seconds-me.daily()>=86400) {
                    me=new Account(me.name(),Math.min(MAX_COINS,me.coins()+DAILY_COINS),seconds,me.messages());
                    status="Бонус: +"+DAILY_COINS+" монет";
                } else status="Бонус уже получен. Возвращайтесь завтра";
            }
            case "paint" -> {
                int rgb=request.value();ItemStack phone=heldPhone(p);
                if(rgb<0 || rgb>0xFFFFFF) status="Некорректный RGB";
                else if(PhoneItem.color(phone)==rgb) status="Этот цвет уже установлен";
                else if(me.coins()<PhoneItem.PAINT_PRICE) status="Недостаточно монет казино";
                else {
                    me=me.balance(me.coins()-PhoneItem.PAINT_PRICE);
                    PhoneItem.color(phone,rgb);p.inventoryMenu.broadcastChanges();
                    status="Цвет корпуса изменён";
                }
            }
            case "spin" -> {
                if(now-LAST_SPIN.getOrDefault(uuid,0L)<1800) return;
                int bet=request.value(); if(bet!=10 && bet!=50 && bet!=100) return;
                if(me.coins()<bet) status="Недостаточно монет";
                else {
                    LAST_SPIN.put(uuid,now);
                    a=p.getRandom().nextInt(6); b=p.getRandom().nextInt(6); c=p.getRandom().nextInt(6);
                    int payout=payout(a,b,c,bet); me=me.balance(Math.min(MAX_COINS,me.coins()-bet+payout));
                    status=payout>bet ? "Выигрыш: +"+(payout-bet) : payout==bet ? "Ставка возвращена" : "Проигрыш: −"+bet;
                    spin=now;
                }
            }
            case "message" -> {
                String text=request.text().strip();
                if(text.isEmpty() || text.codePoints().anyMatch(ch->Character.isISOControl(ch)||ch==0x00A7))return;
                status=PhoneChat.flood(uuid,text,now);if(!status.isEmpty())break;
                PhoneChat.deliver(p,request.target(),"text","",0,text,now);return;
            }
            default -> { return; }
        }
        map.put(id,me); save(p,map); send(p,map,false,status,a,b,c,spin);
    }
    static void appendMedia(ServerPlayer p,String target,String kind,String ref,int duration,String body) {
        appendMedia(p,target,kind,ref,duration,body,System.currentTimeMillis());
    }
    static void appendMedia(ServerPlayer p,String target,String kind,String ref,int duration,String body,long now) {
        String rejection=PhoneChat.flood(p.getUUID(),kind+":"+ref,now);
        if(!rejection.isEmpty()){send(p,accounts(p),false,rejection,-1,-1,-1,0);return;}
        PhoneChat.deliver(p,target,kind,ref,duration,body,now);
    }
    private PhoneService() {}
}
