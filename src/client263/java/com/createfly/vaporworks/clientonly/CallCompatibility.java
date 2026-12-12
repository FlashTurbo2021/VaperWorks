package com.createfly.vaporworks.clientonly;

import com.createfly.vaporworks.PhoneComms;
import com.createfly.vaporworks.client.PhoneClient;
import com.createfly.vaporworks.client.PhoneScreen;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Optional adapters reuse the installed mod's manager, networking and lifecycle. */
public final class CallCompatibility {
    private static final String FOX="dev.yukiinotenshi.simplephonepromax.", LEGACY="com.yogurt278990.simplevoicecall.";
    private static String preference=load(),last="idle";
    private static PhoneScreen phone;
    private static long ringingSince;
    public static List<String> engines(){
        var result=new ArrayList<String>();result.add("builtin");
        if(loaded("svc-fox-mobile"))result.add("fox");
        result.add("legacy");return result;
    }
    public static String selected(){return engines().contains(preference)?preference:"builtin";}
    public static String label(String id){return switch(id){case "fox"->"Fox Mobile";case "legacy"->"Simple Voice Call · Legacy";default->"Vaporworks · Simple Voice Chat";};}
    public static boolean select(String id){
        if(!engines().contains(id)||!VoiceBridgeCalls.idle()||busy()){RelayClient.status="Сначала заверши текущий звонок";return false;}
        try{
            if(!id.equals("builtin")&&loaded("svc-fox-mobile")&&(!id.equals("legacy")||loaded("simple-voice-call"))&&!Boolean.TRUE.equals(invoke(Class.forName(FOX+"compat.CallStandard"),"select",id))){RelayClient.status="Система звонков занята или недоступна";return false;}
            preference=id;Files.createDirectories(file().getParent());Files.writeString(file(),id);RelayClient.status="Выбрано: "+label(id);return true;
        }catch(ReflectiveOperationException|java.io.IOException e){failure(e);return false;}
    }
    public static boolean external(){return selected().equals("fox")||selected().equals("legacy")&&loaded("simple-voice-call");}
    public static boolean legacy(){return selected().equals("legacy");}
    private static final Properties options=loadOptions();
    private static Properties loadOptions(){var p=new Properties();try(var in=Files.newInputStream(file().resolveSibling("call-options.properties"))){p.load(in);}catch(java.io.IOException ignored){}return p;}
    private static boolean editable(){if(!VoiceBridgeCalls.idle()||busy()){RelayClient.status="Сначала заверши текущий звонок";return false;}return true;}
    private static void saveOptions(){try{Files.createDirectories(file().getParent());try(var out=Files.newOutputStream(file().resolveSibling("call-options.properties"))){options.store(out,"Voice call group settings");}}catch(java.io.IOException e){failure(e);}}
    public static boolean customGroup(String engine){return options.containsKey(engine+".group");}
    public static String groupMode(String engine){return options.getProperty(engine+".group",engine.equals("fox")?"OPEN":"NORMAL");}
    public static String groupLabel(String engine){if(engine.equals("fox")&&!customGroup(engine))return "По умолчанию Fox Mobile";return switch(groupMode(engine)){case "OPEN"->"Открытая · слышно окружающим";case "ISOLATED"->"Изолированная · только участники";default->"Обычная · приватный разговор";};}
    public static void cycleGroup(String engine){if(!editable())return;String next=switch(groupMode(engine)){case "NORMAL"->"OPEN";case "OPEN"->"ISOLATED";default->"NORMAL";};options.setProperty(engine+".group",next);saveOptions();}
    public static boolean foxPassword(){try{return Class.forName(FOX+"SimpleVoiceCallClient").getField("config").get(null).getClass().getField("passwordProtectedCalls").getBoolean(foxConfig());}catch(ReflectiveOperationException|RuntimeException e){return true;}}
    private static Object foxConfig()throws ReflectiveOperationException{return Class.forName(FOX+"SimpleVoiceCallClient").getField("config").get(null);}
    public static void toggleFoxPassword(){if(!editable())return;try{Object config=foxConfig();config.getClass().getField("passwordProtectedCalls").setBoolean(config,!foxPassword());invoke(config,"save");}catch(ReflectiveOperationException|RuntimeException e){failure(e);}}
    private static Object manager()throws ReflectiveOperationException{return Class.forName((loaded("svc-fox-mobile")?FOX:LEGACY)+"SimpleVoiceCallClient").getField("callManager").get(null);}
    private static String phase(Object manager)throws ReflectiveOperationException{
        return switch(String.valueOf(invoke(manager,"getState"))){case "INCOMING_RINGING"->"incoming";case "OUTGOING_RINGING"->"outgoing";case "ACTIVE"->"active";default->"idle";};
    }
    public static boolean busy(){if(!loaded("svc-fox-mobile")&&!loaded("simple-voice-call"))return false;try{Object m=manager();return m!=null&&Boolean.TRUE.equals(invoke(m,"isInCall"));}catch(ReflectiveOperationException e){return false;}}
    public static void dial(UUID target){
        try{var mc=Minecraft.getInstance();var info=mc.getConnection()==null?null:mc.getConnection().getPlayerInfo(target);Object m=manager();
            if(info==null){RelayClient.status="Абонент уже вышел с игрового сервера";return;}
            if(m==null){RelayClient.status="Телефонный мод не подключён; для контактов MAX используется сервис MAX";return;}
            if(!Boolean.TRUE.equals(invoke(m,"startOutgoingCall",info.getProfile().name(),target))){RelayClient.status="Не удалось начать звонок";return;}
            invoke(network(),"sendCallRequest",target,info.getProfile().name());
            tick(mc);
        }catch(ReflectiveOperationException|RuntimeException e){failure(e);}
    }
    public record FoxContact(String name, String number) {}

    public static List<FoxContact> foxContacts() {
        try {
            Object config = foxConfig();
            if (config == null) return List.of();
            var contacts = (List<?>) config.getClass().getField("contacts").get(config);
            var profiles = Class.forName(FOX + "phone.ServerProfiles");
            var result = new LinkedHashMap<String, FoxContact>();
            for (Object contact : contacts) {
                var type = contact.getClass();
                String scope = (String) type.getField("server").get(contact);
                String number = (String) type.getField("number").get(contact);
                if (number == null || number.isBlank()
                        || !Boolean.TRUE.equals(invoke(profiles, "matches", scope))) continue;
                String name = (String) type.getField("nickname").get(contact);
                if (name == null || name.isBlank()) name = (String) type.getField("name").get(contact);
                result.putIfAbsent(number, new FoxContact(name == null || name.isBlank() ? number : name, number));
            }
            return List.copyOf(result.values());
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            return List.of();
        }
    }

    public static void dialFoxNumber(String number, String name, BooleanSupplier ready, Consumer<String> done) {
        if (!number.matches("[+0-9 ()-]*[0-9][0-9 ()-]*")) {
            done.accept("Введите номер Fox Mobile");
            return;
        }
        try {
            var mc = Minecraft.getInstance();
            var dialer = Class.forName(FOX + "phone.PhoneDialer");
            var organizations = Class.forName(FOX + "network.OrganizationCalls");
            if (busy() || Boolean.TRUE.equals(invoke(organizations, "queued"))) {
                done.accept("Сначала завершите текущий звонок");
                return;
            }
            var lookup = (CompletableFuture<?>) invoke(dialer, "resolve", number);
            lookup.whenComplete((target, error) -> mc.execute(() -> {
                try {
                    if (!ready.getAsBoolean()) {
                        if (target == null && Boolean.TRUE.equals(invoke(organizations, "queued"))) invoke(organizations, "cancel");
                        done.accept("");
                        return;
                    }
                    if (error != null) {
                        done.accept("Поиск номера недоступен");
                    } else if (target == null) {
                        done.accept(Boolean.TRUE.equals(invoke(organizations, "queued"))
                                ? String.valueOf(invoke(organizations, "status")) : "Номер не найден");
                    } else if (busy()) {
                        done.accept("Сначала завершите текущий звонок");
                    } else if (Boolean.TRUE.equals(invoke(dialer, "call", target, name, number))) {
                        tick(mc);
                        done.accept("");
                    } else {
                        done.accept("Абонент недоступен");
                    }
                } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                    done.accept("Звонки Fox Mobile недоступны");
                }
            }));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            done.accept("Звонки Fox Mobile недоступны");
        }
    }

    private static Class<?> network()throws ClassNotFoundException{return Class.forName((loaded("svc-fox-mobile")?FOX:LEGACY)+"network.ModNetworking");}
    public static void accept(){try{var mc=Minecraft.getInstance();Object m=manager();if(mc.player!=null)invoke(network(),"sendCallAccept",mc.player.getUUID(),invoke(m,"getOtherPlayerUuid"));tick(mc);}catch(ReflectiveOperationException|RuntimeException e){failure(e);}}
    public static void hangup(){try{var mc=Minecraft.getInstance();Object m=manager();boolean incoming=phase(m).equals("incoming");Object peer=invoke(m,"getOtherPlayerUuid");if(mc.player!=null&&peer!=null)invoke(network(),incoming?"sendCallDecline":"sendCallHangup",mc.player.getUUID(),peer);invoke(m,incoming?"declineCall":"endCall");tick(mc);}catch(ReflectiveOperationException|RuntimeException e){failure(e);}}
    public static void tick(Minecraft mc){
        if(!external())return;
        try{Object m=manager();if(m==null){if(!last.equals("idle"))clear();return;}String state=phase(m);
            if(state.equals("incoming")||state.equals("outgoing")){
                if(!state.equals(last)||ringingSince==0)ringingSince=System.currentTimeMillis();
                Object peer=invoke(m,"getOtherPlayerUuid");
                if(System.currentTimeMillis()-ringingSince>=30000||peer instanceof UUID uuid&&(mc.getConnection()==null||mc.getConnection().getPlayerInfo(uuid)==null)){
                    invoke(m,"connectionLost");state="idle";RelayClient.status="Абонент не ответил или отключился";
                }
            }else ringingSince=0;
            if(mc.player==null&&!state.equals("idle")){invoke(m,"connectionLost");state="idle";}
            if(state.equals("idle")&&last.equals("idle"))return;
            if(state.equals("idle"))VoiceBridgeCalls.externalEnded();
            if(state.equals("incoming")){Object sound=Class.forName((loaded("svc-fox-mobile")?FOX:LEGACY)+"SimpleVoiceCallClient").getField("soundManager").get(null);if(sound!=null)invoke(sound,"stopRing");}
            if(mc.gui.screen() instanceof PhoneScreen screen)phone=screen;
            if(mc.gui.screen()!=null){String screenName=mc.gui.screen().getClass().getName();if((screenName.startsWith(FOX)||screenName.startsWith(LEGACY))&&(screenName.endsWith(".ActiveCallScreen")||screenName.endsWith(".IncomingCallScreen")))mc.gui.setScreen(phone);}
            Object uuid=invoke(m,"getOtherPlayerUuid"),name=invoke(m,"getOtherPlayerName");
            long duration=((Number)invoke(m,"getCallDurationMs")).longValue();
            var snapshot=new PhoneComms.State(state,uuid==null?"":"svc:"+uuid,name==null?"":name.toString(),true,false,(int)(duration/1000),"");
            PhoneClient.comms.state=snapshot;if(mc.gui.screen() instanceof PhoneScreen screen)screen.acceptComms(snapshot);last=state;if(state.equals("idle"))phone=null;
        }catch(ReflectiveOperationException|RuntimeException e){if(!last.equals("idle"))clear();failure(e);}
    }
    private static void clear(){
        VoiceBridgeCalls.externalEnded();last="idle";ringingSince=0;phone=null;
        var state=new PhoneComms.State("idle","","",false,false,0,"");PhoneClient.comms.state=state;
        if(Minecraft.getInstance().gui.screen() instanceof PhoneScreen screen)screen.acceptComms(state);
    }
    private static Object invoke(Object owner,String name,Object... args)throws ReflectiveOperationException{
        if(owner==null)throw new IllegalStateException("Call manager is not initialized");Class<?> type=owner instanceof Class<?> c?c:owner.getClass();
        for(Method method:type.getMethods())if(method.getName().equals(name)&&method.getParameterCount()==args.length){boolean match=true;Class<?>[] types=method.getParameterTypes();for(int i=0;i<args.length;i++)if(args[i]!=null&&!types[i].isInstance(args[i]))match=false;if(match)return method.invoke(owner instanceof Class<?>?null:owner,args);}
        throw new NoSuchMethodException(type.getName()+"."+name);
    }
    private static boolean loaded(String id){return FabricLoader.getInstance().isModLoaded(id);}
    private static Path file(){return FabricLoader.getInstance().getConfigDir().resolve("vaporworks-client/call-standard.txt");}
    private static String load(){try{return Files.readString(file()).trim();}catch(java.io.IOException e){return "";}}
    private static void failure(Exception e){RelayClient.status="Не удалось обратиться к системе звонков";ClientMod.LOG.debug("Optional call adapter unavailable",e);}
    private CallCompatibility(){}
}
