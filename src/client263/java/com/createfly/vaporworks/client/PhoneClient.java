package com.createfly.vaporworks.client;

import com.createfly.vaporworks.*;
import com.createfly.vaporworks.clientonly.*;
import com.google.gson.*;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import java.nio.file.*;
import java.util.*;

/** Original phone UI backed by local preferences and the signed external relay. */
public final class PhoneClient {
    public static long vibrationUntil;
    public static boolean capture,callMicrophoneMuted,callSpeakerMuted;
    public static final Comms comms=new Comms();
    public static final class Comms {public PhoneComms.State state=new PhoneComms.State("idle","","",false,false,0,"");}
    private static PhoneDurakGame cards;
    private static boolean onlineCards=true;
    private static long nextSync;
    private static Ledger ledger;
    private static Path ledgerPath;
    private static final class Ledger {int coins=500,color=0xffffff,strap=0x30363b,mode,ringtone,notification;long daily;Integer modelColor;Map<String,Integer> phoneColors=new HashMap<>();String customRingtone="",ringtoneName="";boolean preferFox;String miFirmware="HYPER";}
    public static boolean preferFox(){return ledger().preferFox;}
    public static void preferFox(boolean value){ledger().preferFox=value;save();}
    public static void openPreferred(){
        if(preferFox()&&FoxMobileApp.open(Minecraft.getInstance()))return;
        open();
        if(preferFox()&&Minecraft.getInstance().gui.screen() instanceof PhoneScreen screen)
            screen.feedback(net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("voicechat")?"Не удалось открыть Fox Mobile":"Для Fox Mobile нужен Simple Voice Chat");
    }
    public static String ringtoneTitle(){var l=ledger();return l.customRingtone!=null&&!l.customRingtone.isBlank()?l.ringtoneName:PhoneAlerts.RINGTONES[Math.floorMod(l.ringtone,3)];}
    public static void importRingtone(Path source,PhoneScreen screen){
        Path destination=RelayClient.DIR.resolve("ringtones/"+hash(scope())+".pcm");var account=ledger();
        Thread.ofPlatform().start(()->{try{RingtoneAudio.importFile(source,destination);Minecraft.getInstance().execute(()->{if(ledger()!=account)return;account.customRingtone=destination.toString();account.ringtoneName=source.getFileName().toString();save();screen.feedback("Рингтон сохранён");screen.refresh();});}catch(Exception e){Minecraft.getInstance().execute(()->screen.feedback("Рингтон: "+e.getMessage()));}});
    }
    public static int strapColor(){return Minecraft.getInstance().player==null?0x30363b:ledger().strap;}
    public static Integer modelColor(){return modelColor(device());}
    public static Integer modelColor(String phone){
        if(Minecraft.getInstance().player==null)return null;
        var l=ledger();
        Integer saved=l.phoneColors==null?null:l.phoneColors.get(phone);
        if(saved!=null)return saved;
        if(l.modelColor!=null)return l.modelColor;
        return l.color!=0xffffff?Integer.valueOf(l.color):null;
    }
    public static boolean isPhone(ItemStack stack){if(LaptopDevices.isLaptop(stack)||LandlineScreen.kind(stack)==LandlineControls.Kind.KEYPAD)return true;var d=ClientMod.device(stack);return d!=null&&d.model().kind().equals("phone");}
    public static String device(){var p=Minecraft.getInstance().player;if(p==null)return "samsung";var stack=PhoneHandMode.raised()?PhoneHandMode.findPhone(Minecraft.getInstance()):p.getMainHandItem();if(!isPhone(stack))stack=p.getOffhandItem();if(!isPhone(stack)&&PhoneHandMode.raised())stack=PhoneHandMode.findPhone(Minecraft.getInstance());var d=ClientMod.device(stack);return d==null?"samsung":d.model().id();}
    enum MiFirmware {
        HYPER("HyperOS", "handset_007"),
        COLOR("ColorOS", "handset_011"),
        IOS("iOS", "handset_001"),
        PIXEL("Pixel UI", "handset_003"),
        WINDOWS("Windows", "windows_phone");

        final String label;
        final String style;

        MiFirmware(String label, String style) {
            this.label = label;
            this.style = style;
        }
    }

    static MiFirmware miFirmware() {
        String saved = ledger().miFirmware;
        for (MiFirmware firmware : MiFirmware.values()) {
            if (firmware.name().equals(saved)) return firmware;
        }
        return MiFirmware.HYPER;
    }

    static void miFirmware(MiFirmware firmware) {
        ledger().miFirmware = firmware.name();
        save();
    }

    private static String scope(){var mc=Minecraft.getInstance();String server=mc.getCurrentServer()==null?"singleplayer:"+(mc.getSingleplayerServer()==null?"local":mc.getSingleplayerServer().getWorldData().getLevelName()):RelayClient.normalizeRoom(mc.getCurrentServer().ip);return server+"|"+(mc.player==null?"":mc.player.getUUID());}
    private static String hash(String s){try{return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(s.getBytes(java.nio.charset.StandardCharsets.UTF_8))).substring(0,24);}catch(Exception e){throw new IllegalStateException(e);}}
    static Path themePath(){return RelayClient.DIR.resolve("phone-"+hash(scope())+"-"+device()+".json");}
    static void write(Path path,String value)throws java.io.IOException{Files.createDirectories(path.getParent());Path tmp=Files.createTempFile(path.getParent(),"phone-",".tmp");try{Files.writeString(tmp,value);try{Files.move(tmp,path,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException e){Files.move(tmp,path,StandardCopyOption.REPLACE_EXISTING);}}finally{Files.deleteIfExists(tmp);}}
    private static Ledger ledger(){Path path=RelayClient.DIR.resolve("phone-account-"+hash(scope())+".json");if(!path.equals(ledgerPath)){ledgerPath=path;ledger=null;try{if(Files.exists(path))ledger=PhoneData.JSON.fromJson(Files.readString(path),Ledger.class);}catch(Exception ignored){}if(ledger==null)ledger=new Ledger();}return ledger;}
    private static void save(){try{write(ledgerPath,PhoneData.JSON.toJson(ledger));}catch(Exception e){ClientMod.LOG.warn("Cannot save phone account",e);}}
    public static void open(){Minecraft.getInstance().gui.setScreen(new PhoneScreen(snapshot()));}
    static void openCall() {
        var screen = new PhoneScreen(snapshot());
        screen.openFromHand("home");
        Minecraft.getInstance().gui.setScreen(screen);
    }
    static void openFromHand(String app) {
        var screen = new PhoneScreen(snapshot());
        screen.openFromHand(app);
        screen.handDisplay(true);
        Minecraft.getInstance().gui.setScreen(screen);
    }
    public static void openLaptop(){Minecraft.getInstance().gui.setScreen(new PhoneScreen(snapshot(),true));}
    public static void openComputer(ItemStack stack){var profile=LaptopDevices.profile(stack);if(profile!=null)Minecraft.getInstance().gui.setScreen(new PhoneScreen(snapshot(),profile));}
    static String str(JsonObject o,String key){return o.has(key)&&!o.get(key).isJsonNull()?o.get(key).getAsString():"";}
    private static String self(){return RelayClient.account.isBlank()?Minecraft.getInstance().player.getUUID().toString():RelayClient.account;}
    public static PhoneData.Snapshot snapshot(){
        Ledger l=ledger();List<PhoneData.Contact> contacts=new ArrayList<>();Map<String,String> names=new HashMap<>();String me=self();
        for(var v:RelayClient.list("users")){var u=v.getAsJsonObject();String id=str(u,"account"),name=str(u,"nick");names.put(id,name);if(!id.equals(me))contacts.add(new PhoneData.Contact(id,name,online(u)));}
        for(var v:RelayClient.list("groups")){var g=v.getAsJsonObject();String id=str(g,"id"),name=(g.has("channel")&&g.get("channel").getAsBoolean()?"Канал · ":"Группа · ")+str(g,"name");names.put(id,name);contacts.add(new PhoneData.Contact(id,name,true));}
        List<PhoneData.Message> messages=new ArrayList<>();for(var v:RelayClient.messages()){var m=v.getAsJsonObject();if(str(m,"body").startsWith(VoiceBridgeCalls.PREFIX)||PhotoMessages.isAttachment(str(m,"body")))continue;String from=str(m,"sender"),to=str(m,"target");String name=str(m,"nick");if(name.isBlank())name=names.getOrDefault(from,from);messages.add(new PhoneData.Message(from,name,to,names.getOrDefault(to,to),str(m,"body"),m.has("at")?m.get("at").getAsLong()*1000:0));}
        for(var photo:RelayClient.photos()){var m=photo.message();String from=str(m,"sender"),to=str(m,"target"),name=str(m,"nick");if(name.isBlank())name=names.getOrDefault(from,from);messages.add(new PhoneData.Message(from,name,to,names.getOrDefault(to,to),"Фотография",m.get("at").getAsLong()*1000,"photo",photo.ref(),0));}
        for(var media:RelayClient.rounds()){
            var m=media.message();
            String from=str(m,"sender"),to=str(m,"target"),name=str(m,"nick");
            if(name.isBlank())name=names.getOrDefault(from,from);
            boolean voice=media.ref().startsWith(RoundMessages.VOICE_REF);
            messages.add(new PhoneData.Message(from,name,to,names.getOrDefault(to,to),voice?"Голосовое":"Кружок",
                m.get("at").getAsLong()*1000,voice?"voice":"round",media.ref(),media.seconds()));
        }
        messages.sort(Comparator.comparingLong(PhoneData.Message::time));
        return new PhoneData.Snapshot(false,me,l.coins,Math.max(0,(l.daily+86400000-System.currentTimeMillis())/1000),List.copyOf(contacts),List.copyOf(messages),List.of(),"",0,0,0,0,0,0,0,false,100,java.util.Objects.requireNonNullElse(modelColor(),0xffffff),0,0,true,l.mode,l.ringtone,l.notification,0);
    }
    static PhoneData.Group group(String target){
        for(var v:RelayClient.list("groups")){var g=v.getAsJsonObject();if(!str(g,"id").equals(target))continue;
            List<String> members=new ArrayList<>(),admins=new ArrayList<>();if(g.has("members"))for(var id:g.getAsJsonArray("members"))members.add(id.getAsString());if(g.has("admins"))for(var id:g.getAsJsonArray("admins"))admins.add(id.getAsString());return new PhoneData.Group(target,str(g,"name"),str(g,"owner"),members,g.has("channel")&&g.get("channel").getAsBoolean(),admins);}
        return null;
    }
    static void tick(PhoneScreen screen){if(cards!=null&&cards.botStep(System.currentTimeMillis()))screen.acceptCards(new PhoneDurak.State(List.of(),cards.view(Minecraft.getInstance().player.getUUID().toString()),""));long now=System.currentTimeMillis();if(now>=nextSync){nextSync=now+500;screen.refresh();screen.refreshGroup();screen.refreshNumberDirectory();}}
    private static String contactNoticeScope="";
    private static final Set<String> contactNotices=new HashSet<>();
    private static final Map<String,String> pendingContactNotices=new LinkedHashMap<>();
    static String nextContactNotice(){
        var notices=pendingContactNotices.values().iterator();
        if(!notices.hasNext())return null;
        String nickname=notices.next();
        notices.remove();
        return nickname;
    }
    private static void contactNotifications(){
        String current=RelayClient.endpoint+"|"+RelayClient.room+"|"+RelayClient.account;
        if(!current.equals(contactNoticeScope)){contactNoticeScope=current;contactNotices.clear();pendingContactNotices.clear();}
        var mc=Minecraft.getInstance();if(mc.player==null)return;
        Set<String> active=new HashSet<>();
        for(var value:RelayClient.list("contactRequests")){
            var request=value.getAsJsonObject();
            String key=str(request,"account")+":"+str(request,"at"),nickname=str(request,"nick");
            active.add(key);
            if(!contactNotices.add(key))continue;
            pendingContactNotices.put(key,nickname);
            if(!(mc.gui.screen() instanceof PhoneScreen)){
                var title=net.minecraft.network.chat.Component.literal("MAX · Обмен контактами");
                var body=net.minecraft.network.chat.Component.literal(nickname+" отправил запрос");
                net.minecraft.client.gui.components.toasts.SystemToast.add(mc.gui.toastManager(),
                        new net.minecraft.client.gui.components.toasts.SystemToast.SystemToastId(6500),title,body);
            }
        }
        pendingContactNotices.keySet().retainAll(active);
        contactNotices.retainAll(active);
    }
    public static void relayUpdated(){contactNotifications();var mc=Minecraft.getInstance();if(mc.player!=null&&mc.gui.screen() instanceof PhoneScreen screen){screen.refresh();screen.refreshGroup();screen.refreshNumberDirectory();acceptOnlineCards(screen);screen.acceptFour(RelayClient.view.has("four")?RelayClient.view.getAsJsonObject("four"):new JsonObject());}}
    private static void acceptOnlineCards(PhoneScreen screen){
        if(!onlineCards||!RelayClient.view.has("durak"))return;
        try{var state=RelayClient.view.getAsJsonObject("durak").deepCopy();
            if(state.has("game")&&!state.get("game").isJsonNull()){var game=state.getAsJsonObject("game");String me=Minecraft.getInstance().player.getUUID().toString();
                if(str(game,"owner").equals(RelayClient.account))game.addProperty("owner",me);
                for(var item:game.getAsJsonArray("players")){var player=item.getAsJsonObject();if(str(player,"id").equals(RelayClient.account))player.addProperty("id",me);}
            }
            screen.acceptCards(PhoneData.JSON.fromJson(state,PhoneDurak.State.class));
        }catch(RuntimeException e){screen.feedback("Не удалось обновить онлайн-стол");}
    }
    public static void received(JsonArray messages){
        var mc=Minecraft.getInstance();if(mc.player==null||messages.isEmpty())return;
        for(var v:messages)VoiceBridgeCalls.receive(v.getAsJsonObject());
        boolean hasPhone=false;for(int i=0;i<mc.player.getInventory().getContainerSize();i++)if(isPhone(mc.player.getInventory().getItem(i))){hasPhone=true;break;}if(!hasPhone)return;
        JsonObject last=null;for(var v:messages){var m=v.getAsJsonObject();if(!str(m,"body").startsWith(VoiceBridgeCalls.PREFIX)&&!PhotoMessages.isAttachment(str(m,"body"))&&!str(m,"sender").equals(self())&&m.has("at")&&System.currentTimeMillis()/1000-m.get("at").getAsLong()<15)last=m;}if(last==null)return;
        Ledger l=ledger();if(l.mode==2)return;String sender=str(last,"sender");for(var u:RelayClient.list("users")){var value=u.getAsJsonObject();if(str(value,"account").equals(sender)){sender=str(value,"nick");break;}}
        String text="MAX · "+sender+": "+str(last,"body");mc.gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.literal(text),false);if(mc.gui.screen() instanceof PhoneScreen screen)screen.feedback(text);
        if(l.mode==0)preview(false,l.notification);else vibrationUntil=System.currentTimeMillis()+600;
    }
    private static boolean online(JsonObject user){
        if(user.has("online"))return user.get("online").getAsBoolean();
        return user.has("seen")&&System.currentTimeMillis()/1000-user.get("seen").getAsLong()<15;
    }
    private static long nextRing;
    private static net.minecraft.client.resources.sounds.SimpleSoundInstance ringing;
    public static void tickCalls(Minecraft mc){
        if(mc.player!=null&&mc.gui.screen() instanceof PhoneScreen screen)tick(screen);
        VoiceBridgeCalls.tick(mc);
        PhoneCallView.tick(mc);
        if(!VoiceBridgeCalls.incoming()||mc.player==null) {stopRinging(mc);return;}
        var l=ledger();
        if(l.mode!=0){stopRinging(mc);if(l.mode==1&&System.currentTimeMillis()>=nextVibration){nextVibration=System.currentTimeMillis()+4000;vibrationUntil=System.currentTimeMillis()+800;}return;}
        if(System.currentTimeMillis()>=nextRing){
            nextRing=System.currentTimeMillis()+4000;
            if(ringing!=null)mc.getSoundManager().stop(ringing);
            if(l.customRingtone!=null&&!l.customRingtone.isBlank())try{nextRing=System.currentTimeMillis()+RingtoneAudio.custom(l.customRingtone,true);return;}catch(Exception e){ClientMod.LOG.warn("Cannot play custom ringtone",e);}
            var sound=net.minecraft.sounds.SoundEvent.createVariableRangeEvent(net.minecraft.resources.Identifier.fromNamespaceAndPath("vaporworks","phone_ring_"+Math.floorMod(l.ringtone,3)));
            ringing=net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(sound,1,2);
            mc.getSoundManager().play(ringing);
            RingtoneAudio.start(l.ringtone);
        }
    }
    private static long nextVibration;
    private static void stopRinging(Minecraft mc){
        if(ringing!=null){mc.getSoundManager().stop(ringing);ringing=null;}
        if(nextRing>0)RingtoneAudio.stop();nextRing=0;
    }
    private static void preview(boolean ring,int variant){var sound=net.minecraft.sounds.SoundEvent.createVariableRangeEvent(net.minecraft.resources.Identifier.fromNamespaceAndPath("vaporworks",(ring?"phone_ring_":"phone_notify_")+Math.floorMod(variant,3)));Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(sound,1));}
    static void audioExtension(Path file)throws java.io.IOException{String name=file.getFileName().toString().toLowerCase(Locale.ROOT);if(!name.endsWith(".mp3")&&!name.endsWith(".wav"))throw new java.io.IOException("Поддерживаются MP3 и WAV");}
    static void action(PhoneScreen screen,String action,String target,String text,int value){
        var mc=Minecraft.getInstance();Ledger l=ledger();String actor=mc.player==null?"":mc.player.getUUID().toString();
        switch(action){
            case "sync" -> screen.refresh();
            case "close","preferences" -> {}
            case "message" -> {RelayClient.message(target,text);screen.feedback(RelayClient.endpoint.isEmpty()?RelayClient.status:"Сообщение в очереди");}
            case "groupcreate","channelcreate" -> {JsonObject p=new JsonObject();p.addProperty("op","group");p.addProperty("name",text);p.addProperty("channel",action.equals("channelcreate"));p.add("members",PhoneData.JSON.toJsonTree(Arrays.stream(target.split(",")).filter(s->!s.isBlank()).toList()));RelayClient.send(p);screen.feedback("Запрос создания отправлен");}
            case "groupleave" -> {JsonObject p=new JsonObject();p.addProperty("op","leave");p.addProperty("target",target);RelayClient.send(p);}
            case "channeladmin" -> {JsonObject p=new JsonObject();p.addProperty("op","admin");p.addProperty("target",target);p.addProperty("member",text);p.addProperty("enabled",value!=0);RelayClient.send(p);}
            case "history" -> screen.acceptHistory(new PhonePayload.History(target,PhoneData.dialog(snapshot().messages(),self(),target),false,group(target)));

            case "boomboxcontrol" -> {if(target.equals("strapcolor")){l.strap=value&0xffffff;save();screen.feedback("Цвет ремня сохранён");}}
            case "callaudio" -> VoiceBridgeCalls.audio(value);
            case "accept" -> VoiceBridgeCalls.accept(value!=0);
            case "hangup" -> VoiceBridgeCalls.hangup();
            case "dial" -> {VoiceBridgeCalls.call(target,value!=0);screen.feedback(RelayClient.status);}
            case "durak" -> {
                if(target.equals("online")||target.equals("join")||target.equals("list")&&cards==null||onlineCards&&!target.equals("bots")){
                    onlineCards=true;cards=null;var request=new JsonObject();request.addProperty("op","durak");request.addProperty("action",target.equals("online")?"create":target);request.addProperty("table",text);request.addProperty("value",value);RelayClient.send(request);acceptOnlineCards(screen);return;
                }
                onlineCards=false;
                if(target.equals("create")||target.equals("bots")){cards=new PhoneDurakGame("local",actor,mc.player.getName().getString());for(int n=0;n<Math.clamp(value,1,5);n++)cards.bot();cards.start(actor,new Random());}
                else if(cards!=null)switch(target){case "leave"->cards=null;case "play"->cards.play(actor,value%64,value/64);case "take"->cards.take(actor);case "end"->cards.end(actor);case "start"->cards.start(actor,new Random());case "bot"->cards.bot();}
                screen.acceptCards(new PhoneDurak.State(List.of(),cards==null?null:cards.view(actor),""));
            }
            case "daily" -> {if(System.currentTimeMillis()-l.daily>=86400000){l.coins=Math.min(PhoneData.MAX_COINS,l.coins+200);l.daily=System.currentTimeMillis();save();screen.refresh();}}
            case "spin" -> {if(value!=10&&value!=50&&value!=100)return;if(l.coins<value){screen.feedback("Недостаточно монет");return;}var r=new Random();int a=r.nextInt(6),b=r.nextInt(6),c=r.nextInt(6),win=PhoneData.payout(a,b,c,value);l.coins=Math.clamp(l.coins-value+win,0,PhoneData.MAX_COINS);save();var d=snapshot();screen.accept(new PhoneData.Snapshot(false,d.self(),d.coins(),d.dailyInSeconds(),d.contacts(),d.messages(),d.offers(),win>0?"Выигрыш: "+win:"Без выигрыша",a,b,c,System.nanoTime(),0,0,0,false,100,java.util.Objects.requireNonNullElse(modelColor(),0xffffff),0,0,true,l.mode,l.ringtone,l.notification,0));}
            case "paint" -> {if(l.phoneColors==null)l.phoneColors=new HashMap<>();l.phoneColors.put(device(),value&0xffffff);save();screen.refresh();screen.feedback("Цвет сохранён локально");}
            case "soundmode","ringtone","notification" -> {switch(action){case "soundmode"->l.mode=Math.floorMod(value,3);case "ringtone"->{l.ringtone=Math.floorMod(value,3);l.customRingtone="";l.ringtoneName="";}case "notification"->l.notification=Math.floorMod(value,3);}save();screen.refresh();}
            case "previewring","previewnotify" -> {if(action.equals("previewring")&&l.customRingtone!=null&&!l.customRingtone.isBlank()){try{RingtoneAudio.custom(l.customRingtone,false);}catch(Exception e){screen.feedback("Не удалось воспроизвести рингтон");}return;}preview(action.equals("previewring"),action.equals("previewring")?l.ringtone:l.notification);}
            case "navigator" -> screen.acceptNavigation(new PhoneNavigator.Data(value,System.currentTimeMillis(),mc.level.getOverworldClockTime(),List.of(),List.of(),"Маршруты Create требуют серверного источника данных. Координаты: "+mc.player.blockPosition().toShortString()));
            default -> screen.feedback("Эта функция требует серверной части оригинального мода");
        }
    }
    public static void shutdown(){PhoneBrowser.shutdown();}
    private PhoneClient(){}
}
