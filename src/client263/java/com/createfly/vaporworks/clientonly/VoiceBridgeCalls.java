package com.createfly.vaporworks.clientonly;

import com.createfly.vaporworks.client.PhoneHandset;
import com.createfly.vaporworks.PhoneComms;
import com.createfly.vaporworks.client.PhoneClient;
import com.createfly.vaporworks.client.LandlineControls;
import com.createfly.vaporworks.client.PhoneScreen;
import com.google.gson.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import java.util.*;

/** Signed relay calls and compatible SVC group calls; voice stays in Simple Voice Chat. */
public final class VoiceBridgeCalls {
    public static final String PREFIX="[vw-call:1]";
    private static String peer="",id="",password="",phase="idle",scope="";
    private static long deadline,nextJoin,declineUntil;
    private static UUID legacyGroup,legacyPeer;
    private static String legacyName="";
    private static final Set<UUID> seenLegacy=new HashSet<>();
    private static boolean caller,joined,numberedCall,localCamera,peerCamera,independentCamera;
    private static int cameraRevision, peerCameraRevision;
    private static boolean cameraAnnouncementPending;
    private static String numberedName="";
    private static UUID numberedUuid;
    private static boolean wasMuted,wasDisabled,audioChanged;
    private static boolean ready(){
        if(!FabricLoader.getInstance().isModLoaded("voicechat")){RelayClient.status="Установи Simple Voice Chat для звонков";return false;}
        try{return Adapter.ready();}catch(LinkageError|RuntimeException e){RelayClient.status="Звонок недоступен: "+e.getMessage();return false;}
    }
    static void externalEnded(){if(audioChanged)try{Adapter.audio(wasMuted,wasDisabled);}catch(LinkageError|RuntimeException ignored){}audioChanged=false;}
    public static boolean idle(){return phase.equals("idle");}
    public static boolean video() { return localCamera || peerCamera; }
    public static boolean localCamera() { return phase.equals("active") && localCamera; }
    public static boolean peerCamera() { return phase.equals("active") && peerCamera; }
    public static boolean canToggleCamera() { return phase.equals("active") && independentCamera; }
    private static PhoneHandset localHandset, peerHandset;
    public static PhoneHandset localHandset() { return localHandset; }
    public static PhoneHandset peerHandset() { return peerHandset; }
    private static int sceneVersion = 4;
    public static int sceneVersion() { return sceneVersion; }

    private static int sceneVersion(JsonObject payload) {
        if (!independentCamera) return 4;
        var advertised = payload.get("sceneVersion");
        return advertised != null && advertised.isJsonPrimitive()
                && advertised.getAsJsonPrimitive().isNumber() && advertised.getAsInt() >= 6 ? 6 : 5;
    }
    public static String sceneCallId() {
        return phase.equals("active") && legacyPeer == null && !numberedCall
                && (independentCamera || video()) ? id : "";
    }

    public static void toggleCamera() {
        if (!canToggleCamera()) return;
        localCamera = !localCamera;
        cameraRevision++;
        cameraAnnouncementPending = !signalCamera(localCamera);
        publish();
    }
    public static void call(String target) { call(target,false); }
    public static void call(String target,boolean withVideo){
        String contactAccount=target;
        if(target.startsWith("svc:")){contactAccount="";for(var value:RelayClient.list("users")){var user=value.getAsJsonObject();if(user.has("uuid")&&target.substring(4).equals(user.get("uuid").getAsString())){contactAccount=user.get("account").getAsString();break;}}}
        if(!RelayClient.isContact(contactAccount)){RelayClient.status="Сначала обменяйтесь контактами: Shift + ПКМ с телефоном";return;}

        if(!phase.equals("idle")||CallCompatibility.busy()||target.startsWith("g:")){RelayClient.status="Доступны личные звонки; заверши текущий вызов";return;}
        if(target.startsWith("svc:")&&CallCompatibility.external()){CallCompatibility.dial(UUID.fromString(target.substring(4)));return;}
        if(target.startsWith("svc:")&&!CallCompatibility.legacy()){
            String uuid=target.substring(4),account="";
            for(var value:RelayClient.list("users")){var user=value.getAsJsonObject();if(user.has("uuid")&&uuid.equals(user.get("uuid").getAsString())){account=user.get("account").getAsString();break;}}
            if(account.isEmpty()){RelayClient.status="Для этого игрока выбери Fox Mobile или Legacy; VaperWorks использует сервис MAX";return;}
            target=account;
        }
        // MAX accounts use signed relay signalling regardless of optional phone mods.
        // Their managers only handle direct svc: contacts, not MAX account identities.
        if(!ready())return;
        if(target.startsWith("svc:")){Adapter.legacyDial(UUID.fromString(target.substring(4)));return;}
        if(RelayClient.endpoint.isEmpty()||RelayClient.room.isEmpty()){RelayClient.status="Подключи сервис MAX в настройках телефона";return;}
        if(VoiceBridge.api.getGroup()!=null){RelayClient.status="Сначала выйди из текущей голосовой группы";return;}
        localCamera=withVideo;peer=target;id=UUID.randomUUID().toString();password=UUID.randomUUID().toString().replace("-","").substring(0,20);caller=true;scope=RelayClient.room;
        phase="outgoing";deadline=System.currentTimeMillis()+30000;signal("invite");publish();
    }
    public static boolean numberReady(){
        if(!idle()||!PhoneClient.comms.state.phase().equals("idle")||CallCompatibility.busy()
                ||!FabricLoader.getInstance().isModLoaded("voicechat"))return false;
        try{return VoiceBridge.api!=null&&!VoiceBridge.api.isDisconnected()&&VoiceBridge.api.getGroup()==null;}
        catch(LinkageError|RuntimeException e){return false;}
    }
    static String currentNumberCall(){return numberedCall?id:"";}

    public static String dialNumber(String number){
        if(!RelayClient.phoneDirectory().has("number"))return "Сервис MAX ещё не поддерживает номера";
        if(!idle()||CallCompatibility.busy())return "Заверши текущий вызов";
        if(number.isBlank())return "Введи номер";
        if(!ready())return RelayClient.status;
        if(!numberReady())return "Сначала выйди из текущей голосовой группы";

        var request=new JsonObject();
        String callId=UUID.randomUUID().toString();
        String secret=UUID.randomUUID().toString().replace("-","").substring(0,20);
        request.addProperty("op","phone_dial");
        request.addProperty("number",number);
        request.addProperty("id",callId);
        request.addProperty("password",secret);
        if(!RelayClient.enqueue(request))return RelayClient.status;

        peer="";id=callId;password=secret;caller=true;scope=RelayClient.room;
        numberedCall=true;numberedName=number;numberedUuid=null;
        phase="outgoing";deadline=System.currentTimeMillis()+30000;publish();
        return "";
    }

    static void numberResult(JsonObject result){
        if(!numberedCall||!caller||!phase.equals("outgoing")||!id.equals(value(result,"id")))return;
        if(result.has("error")){reset(value(result,"error"));return;}
        peer=value(result,"peer");
        numberedName=value(result,"name");
        numberedUuid=playerId(value(result,"uuid"));
        publish();
    }
    private static String value(JsonObject object,String key){return object.has(key)?object.get(key).getAsString():"";}
    private static UUID playerId(String value){
        try{return UUID.fromString(value);}catch(IllegalArgumentException e){return null;}
    }
    private static void signal(String action){
        if(legacyPeer!=null)return;
        if(numberedCall){numberSignal(id,action);return;}
        JsonObject p=new JsonObject();p.addProperty("action",action);p.addProperty("id",id);
        if(action.equals("invite"))p.addProperty("password",password);
        if(action.equals("invite")||action.equals("accept")){
            p.addProperty("video",localCamera);
            p.addProperty("camera",localCamera);
            p.addProperty("sceneVersion",6);
            localHandset = PhoneHandset.local();
            p.add("handset", localHandset.encode());
        }
        RelayClient.message(peer,PREFIX+p);
    }
    private static boolean signalCamera(boolean enabled) {
        var payload = new JsonObject();
        payload.addProperty("action", "camera");
        payload.addProperty("id", id);
        payload.addProperty("camera", enabled);
        payload.addProperty("revision", cameraRevision);
        return RelayClient.message(peer, PREFIX + payload);
    }
    private static void numberSignal(String callId,String action){
        var request=new JsonObject();
        request.addProperty("op","phone_signal");
        request.addProperty("action",action);
        request.addProperty("id",callId);
        RelayClient.send(request);
    }
    public static void receive(JsonObject message){
        String body=message.get("body").getAsString(),sender=message.get("sender").getAsString();
        if(!body.startsWith(PREFIX)||sender.equals(RelayClient.account)||System.currentTimeMillis()/1000-message.get("at").getAsLong()>35)return;
        try{
            JsonObject p=JsonParser.parseString(body.substring(PREFIX.length())).getAsJsonObject();String action=p.get("action").getAsString(),incoming=p.get("id").getAsString();UUID.fromString(incoming);
            boolean numbered=p.has("numbered")&&p.get("numbered").getAsBoolean();
            if(action.equals("invite")){
                if(numbered?!numberReady():!phase.equals("idle")||CallCompatibility.busy()||!ready()){
                    if(numbered)numberSignal(incoming,"end");
                    return;
                }
                String secret=p.get("password").getAsString();if(!secret.matches("[a-zA-Z0-9]{20}"))return;
                independentCamera=!numbered&&p.has("camera");
                sceneVersion=sceneVersion(p);
                peerHandset=PhoneHandset.decode(p);
                peerCamera=!numbered&&enabled(p,independentCamera?"camera":"video");
                numberedCall=numbered;numberedName=value(p,"name");numberedUuid=playerId(value(p,"uuid"));
                peer=sender;id=incoming;password=secret;caller=false;scope=RelayClient.room;phase="incoming";deadline=System.currentTimeMillis()+30000;publish();
            }else if(sender.equals(peer)&&incoming.equals(id)&&numbered==numberedCall){
                if(action.equals("accept")&&caller&&phase.equals("outgoing")){
                    independentCamera=!numbered&&p.has("camera");
                    sceneVersion=sceneVersion(p);
                    peerHandset=PhoneHandset.decode(p);
                    peerCamera=!numbered&&enabled(p,independentCamera?"camera":"video");
                    if(!independentCamera) peerCamera=localCamera=localCamera&&peerCamera;
                    phase="connecting";deadline=System.currentTimeMillis()+12000;Adapter.create();publish();
                }else if(action.equals("camera")&&independentCamera&&(phase.equals("active")||phase.equals("connecting"))){
                    int revision = p.get("revision").getAsInt();
                    if (revision > peerCameraRevision) {
                        peerCameraRevision = revision;
                        peerCamera=enabled(p,"camera");
                        publish();
                    }
                }
                else if(action.equals("end"))reset("Вызов завершён");
            }
        }catch(RuntimeException|LinkageError e){ClientMod.LOG.debug("Ignored unavailable call signal",e);}
    }
    private static boolean enabled(JsonObject payload,String key){return payload.has(key)&&payload.get(key).getAsBoolean();}
    public static void accept(){accept(false);}
    public static void accept(boolean withVideo){if(phase.equals("idle")&&CallCompatibility.external()){CallCompatibility.accept();return;}if(!phase.equals("incoming")||!ready())return;if(legacyPeer!=null){phase="connecting";deadline=System.currentTimeMillis()+12000;Adapter.acceptLegacy();publish();return;}localCamera=!numberedCall&&withVideo&&(independentCamera||peerCamera);if(!independentCamera)peerCamera=localCamera;signal("accept");phase="connecting";deadline=System.currentTimeMillis()+12000;nextJoin=0;publish();}
    public static void hangup(){if(phase.equals("idle")&&CallCompatibility.external()){CallCompatibility.hangup();return;}if(phase.equals("idle"))return;UUID decline=legacyPeer!=null&&phase.equals("incoming")?legacyPeer:null;signal("end");reset("Вызов завершён");if(decline!=null){Adapter.declineLegacy(decline);}}
    private static void reset(String status){
        boolean wasNumbered=numberedCall;
        if(joined||phase.equals("connecting")&&caller)try{Adapter.leave();}catch(LinkageError|RuntimeException ignored){}
        if(audioChanged)try{Adapter.audio(wasMuted,wasDisabled);}catch(LinkageError|RuntimeException ignored){}audioChanged=false;
        if(legacyPeer!=null)try{Adapter.leaveLegacy();}catch(LinkageError|RuntimeException ignored){}
        PhoneClient.callMicrophoneMuted = PhoneClient.callSpeakerMuted = false;
        legacyPeer=null;legacyGroup=null;legacyName="";localCamera=peerCamera=independentCamera=false;sceneVersion=4;numberedCall=false;numberedName="";numberedUuid=null;phase="idle";peer=id=password="";joined=false;publish();RelayClient.status=status;
        localHandset=peerHandset=null;
        cameraRevision=peerCameraRevision=0;
        cameraAnnouncementPending=false;
        if(wasNumbered){
            var screen=Minecraft.getInstance().gui.screen();
            if(screen instanceof PhoneScreen phone)phone.numberFeedback(status);
            if(screen instanceof LandlineControls landline)landline.numberFeedback(status);
        }
    }
    public static boolean incoming(){return phase.equals("incoming")||phase.equals("idle")&&PhoneClient.comms.state.phase().equals("incoming");}
    public static void tick(Minecraft mc){
        if(phase.equals("idle"))CallCompatibility.tick(mc);
        if(CallCompatibility.legacy()&&!CallCompatibility.external()&&mc.player!=null&&FabricLoader.getInstance().isModLoaded("voicechat"))try{Adapter.legacyTick(mc);}catch(LinkageError|RuntimeException ignored){}
        if(phase.equals("idle"))return;
        if(mc.player==null||!scope.equals(RelayClient.room)){reset("Соединение закрыто");return;}
        if(System.currentTimeMillis()>deadline&&!phase.equals("active")){hangup();RelayClient.status="Абонент не ответил или голосовая группа недоступна";return;}
        if(phase.equals("connecting")&&System.currentTimeMillis()>=nextJoin){nextJoin=System.currentTimeMillis()+700;try{if(Adapter.connected()){joined=true;phase="active";publish();}else if(!caller&&legacyPeer==null)Adapter.join();}catch(LinkageError|RuntimeException e){hangup();}}
        if(phase.equals("active")){
            if(!ready()||!Adapter.connected())hangup();
            else if(cameraAnnouncementPending)cameraAnnouncementPending=!signalCamera(localCamera);
        }
        if(!phase.equals("idle")&&!peerPresent(mc))hangup();
    }
    /** Resolves the other participant without sending a position or requesting chunks. */
    public static UUID videoPeer() {
        if (numberedUuid != null) return numberedUuid;
        if (legacyPeer != null) return legacyPeer;
        String contact = PhoneClient.comms.state.peer();
        if (contact.startsWith("svc:")) {
            try { return UUID.fromString(contact.substring(4)); }
            catch (IllegalArgumentException ignored) { return null; }
        }
        for (var entry : RelayClient.list("users")) {
            var user = entry.getAsJsonObject();
            if (!user.get("account").getAsString().equals(contact)) continue;
            try { return UUID.fromString(user.get("uuid").getAsString()); }
            catch (IllegalArgumentException ignored) { return null; }
        }
        return null;
    }

    private static boolean peerPresent(Minecraft mc){
        if(numberedCall&&numberedUuid!=null)return mc.getConnection()!=null&&mc.getConnection().getPlayerInfo(numberedUuid)!=null;
        if(legacyPeer!=null)return mc.getConnection()!=null&&mc.getConnection().getPlayerInfo(legacyPeer)!=null;
        for(var v:RelayClient.list("users")){var u=v.getAsJsonObject();if(u.get("account").getAsString().equals(peer))try{return mc.getConnection()!=null&&mc.getConnection().getPlayerInfo(UUID.fromString(u.get("uuid").getAsString()))!=null;}catch(IllegalArgumentException ignored){return false;}}
        return true;
    }
    public static void audio(int flags){if(!phase.equals("active")&&!PhoneClient.comms.state.phase().equals("active"))return;try{if(!audioChanged){wasMuted=VoiceBridge.api.isMuted();wasDisabled=VoiceBridge.api.isDisabled();audioChanged=true;}Adapter.audio((flags&1)!=0,(flags&2)!=0);}catch(LinkageError|RuntimeException e){RelayClient.status="Не удалось изменить звук звонка";}}
    private static String group(){return legacyPeer!=null?legacyName:"VW-"+id.substring(0,12);}
    private static void publish(){
        String name=numberedCall?numberedName:peer;for(var v:RelayClient.list("users")){var u=v.getAsJsonObject();if(u.get("account").getAsString().equals(peer))name=u.get("nick").getAsString();}
        if(legacyPeer!=null&&Minecraft.getInstance().getConnection()!=null){var player=Minecraft.getInstance().getConnection().getPlayerInfo(legacyPeer);if(player!=null)name=player.getProfile().name();}
        var state=new PhoneComms.State(phase,peer,name,true,false,0,"");PhoneClient.comms.state=state;
        if(Minecraft.getInstance().gui.screen() instanceof PhoneScreen screen)screen.acceptComms(state);
    }
    // Independent implementation of the documented SVC C/D group signalling format.
    static String encoded(UUID player){return Base64.getUrlEncoder().withoutPadding().encodeToString(java.nio.ByteBuffer.allocate(16).putLong(player.getMostSignificantBits()).putLong(player.getLeastSignificantBits()).array());}
    private static final class Adapter {
        static void leaveLegacy(){if(VoiceBridge.api!=null&&VoiceBridge.api.getGroup()!=null&&VoiceBridge.api.getGroup().getId().equals(legacyGroup))leave();}
        static void acceptLegacy(){send(new de.maxhenkel.voicechat.net.JoinGroupPacket(legacyGroup,password));}
        static void declineLegacy(UUID target){String name="D"+encoded(target);send(new de.maxhenkel.voicechat.net.CreateGroupPacket(name,name,de.maxhenkel.voicechat.api.Group.Type.NORMAL));declineUntil=System.currentTimeMillis()+1800;}
        private static void legacyDial(UUID target){
            var mc=Minecraft.getInstance();if(mc.player==null||mc.getConnection().getPlayerInfo(target)==null)return;
            if(VoiceBridge.api.getGroup()!=null){RelayClient.status="Сначала выйди из текущей голосовой группы";return;}
            legacyPeer=target;legacyName="C"+encoded(target);peer="svc:"+target;password=legacyName;id=UUID.randomUUID().toString();caller=true;scope=RelayClient.room;
            phase="connecting";deadline=System.currentTimeMillis()+30000;Adapter.create();publish();
        }
        private static void legacyTick(Minecraft mc){
            if(declineUntil!=0){if(System.currentTimeMillis()<declineUntil)return;declineUntil=0;var own=VoiceBridge.api==null?null:VoiceBridge.api.getGroup();if(own!=null&&own.getName().startsWith("D"))Adapter.leave();return;}
            var groups=de.maxhenkel.voicechat.voice.client.ClientManager.getGroupManager().getGroups();
            var states=de.maxhenkel.voicechat.voice.client.ClientManager.getPlayerStateManager().getPlayerStates(false);
            seenLegacy.retainAll(groups.stream().map(g->g.getId()).toList());
            if(legacyPeer!=null){
                var own=VoiceBridge.api==null?null:VoiceBridge.api.getGroup();if(own!=null&&own.getName().equals(legacyName))legacyGroup=own.getId();
                boolean present=legacyGroup!=null&&states.stream().anyMatch(p->p.getUuid().equals(legacyPeer)&&legacyGroup.equals(p.getGroup()));
                if(present&&own!=null&&own.getId().equals(legacyGroup)){if(!phase.equals("active")){joined=true;phase="active";publish();}}
                else if(phase.equals("active")){reset("Абонент завершил вызов");return;}
                if(caller&&groups.stream().anyMatch(g->g.getName().equals("D"+encoded(mc.player.getUUID()))||g.getName().equals("B"+encoded(mc.player.getUUID()))||g.getName().equals("U"+encoded(mc.player.getUUID())))){reset("Абонент отклонил вызов или занят");return;}
            }
            if(!phase.equals("idle")||VoiceBridge.api==null||VoiceBridge.api.isDisconnected()||VoiceBridge.api.getGroup()!=null)return;
            for(var g:groups){
                if(!g.getName().equals("C"+encoded(mc.player.getUUID()))||seenLegacy.contains(g.getId()))continue;
                var source=states.stream().filter(p->g.getId().equals(p.getGroup())&&!p.getUuid().equals(mc.player.getUUID())&&mc.getConnection().getPlayerInfo(p.getUuid())!=null).findFirst();
                if(source.isEmpty())continue;
                seenLegacy.add(g.getId());legacyPeer=source.get().getUuid();legacyGroup=g.getId();legacyName=g.getName();password=g.hasPassword()?legacyName:"";
                peer="svc:"+legacyPeer;id=UUID.randomUUID().toString();caller=false;scope=RelayClient.room;phase="incoming";deadline=System.currentTimeMillis()+30000;publish();break;
            }
        }
        static boolean ready(){var api=VoiceBridge.api;if(api==null||api.isDisconnected()){RelayClient.status="На сервере нет подключения Simple Voice Chat";return false;}return true;}
        static void send(de.maxhenkel.voicechat.net.Packet<?> packet){var c=Minecraft.getInstance().getConnection();if(c!=null)c.send(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(packet));}
        static void create(){send(new de.maxhenkel.voicechat.net.CreateGroupPacket(group(),password,(switch(CallCompatibility.groupMode("builtin")){case "OPEN"->de.maxhenkel.voicechat.api.Group.Type.OPEN;case "ISOLATED"->de.maxhenkel.voicechat.api.Group.Type.ISOLATED;default->de.maxhenkel.voicechat.api.Group.Type.NORMAL;})));}
        static void join(){de.maxhenkel.voicechat.voice.client.ClientManager.getGroupManager().getGroups().stream().filter(g->g.getName().equals(group())).findFirst().ifPresent(g->send(new de.maxhenkel.voicechat.net.JoinGroupPacket(g.getId(),password)));}
        static boolean connected(){var g=VoiceBridge.api.getGroup();return g!=null&&g.getName().equals(group())&&(legacyPeer==null||de.maxhenkel.voicechat.voice.client.ClientManager.getPlayerStateManager().getPlayerStates(false).stream().anyMatch(p->p.getUuid().equals(legacyPeer)&&g.getId().equals(p.getGroup())));}
        static void audio(boolean muted,boolean disabled){var s=de.maxhenkel.voicechat.voice.client.ClientManager.getPlayerStateManager();s.setMuted(muted);s.setDisabled(disabled);}
        static void leave(){send(new de.maxhenkel.voicechat.net.LeaveGroupPacket());}
    }
    private VoiceBridgeCalls(){}
}
