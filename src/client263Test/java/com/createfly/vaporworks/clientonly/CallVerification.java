package com.createfly.vaporworks.clientonly;
import com.createfly.vaporworks.client.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import java.nio.file.*;
import java.util.*;

/** Two actual clients, signed relay, and a separate SVC server; no fabricated player or voice API. */
public final class CallVerification implements ClientModInitializer {
    private final boolean legacy=Boolean.getBoolean("vaporworks.verify.legacyCalls");
    private boolean photoSent,photoSeen;
    private int ticks,phase;private long started,redialAfter;private boolean done;private Path result;
    private final boolean caller=System.getProperty("vaporworks.verify.call","").equals("CallAlice");
    private static final Path SHARED=Path.of(System.getProperty("vaporworks.verify.callDirectory","/mnt/Downloads/Downloads/vaporworks/build/client-26.3/call-check"));
    private static String capture;
    public void onInitializeClient(){ClientTickEvents.END_CLIENT_TICK.register(this::tick);}
    public static void captureFrame(){if(capture==null)return;var mc=Minecraft.getInstance();net.minecraft.client.Screenshot.grab(mc.gameDirectory,capture,mc.gameRenderer.mainRenderTarget(),1,c->{});capture=null;}
    private void check(boolean ok,String reason){if(!ok)throw new AssertionError(reason);ClientMod.LOG.info("CALL CHECK: {}",reason);}
    private void press(Minecraft mc,String text){for(var w:((Screen)mc.gui.screen()).children())if(w instanceof net.minecraft.client.gui.components.AbstractButton b&&b.getMessage().getString().equals(text)){b.onPress(null);return;}throw new AssertionError("Missing button "+text);}
    private static void field(PhoneScreen screen,String name,Object value)throws Exception{var f=PhoneScreen.class.getDeclaredField(name);f.setAccessible(true);f.set(screen,value);}
    private void photo(Minecraft mc,String ref,String recipient,boolean send)throws Exception{
        PhoneClient.open();PhoneScreen screen=(PhoneScreen)mc.gui.screen();
        field(screen,"locked",false);field(screen,"picture",ref);field(screen,"photoRecipient",recipient);field(screen,"contact",recipient);
        var go=PhoneScreen.class.getDeclaredMethod("go",String.class);go.setAccessible(true);go.invoke(screen,"photo");
        if(send)press(mc,"Отправить фото");else capture="max-received-photo.png";
    }
    private void tick(Minecraft mc){if(done)return;ticks++;try{
        if(result==null){result=mc.gameDirectory.toPath().resolve("verification.txt");Files.deleteIfExists(result);Files.createDirectories(SHARED);started=System.currentTimeMillis();}
        if(ticks==1){mc.options.pauseOnLostFocus=false;org.lwjgl.sdl.SDLVideo.SDL_HideWindow(mc.getWindow().handle());}
        if(System.currentTimeMillis()-started>150000)throw new AssertionError("Timeout phase="+phase+" state="+PhoneClient.comms.state+" relay="+RelayClient.status);
        if(ticks%200==0)ClientMod.LOG.info("CALL CHECK phase={} state={} relay={}",phase,PhoneClient.comms.state.phase(),RelayClient.status);
        if(phase<=2&&mc.gui.screen() instanceof net.minecraft.client.gui.screens.DeathScreen&&mc.player!=null){mc.player.respawn();mc.gui.setScreen(null);phase=1;return;}
        if(phase==1&&mc.gui.screen() instanceof DisconnectedScreen){mc.gui.setScreen(new TitleScreen());phase=0;}
        if(phase==0&&mc.gui.screen() instanceof AccessibilityOnboardingScreen)mc.gui.setScreen(new TitleScreen());
        if(phase==0&&ticks>50&&mc.gui.screen() instanceof TitleScreen){ConnectScreen.startConnecting(new TitleScreen(),mc,ServerAddress.parseString(System.getProperty("vaporworks.verify.callServer","127.0.0.1:25591")),new ServerData("Call test","127.0.0.1:25591",ServerData.Type.OTHER),false,null);phase=1;}
        else if(phase==1&&mc.player!=null&&mc.level!=null){RelayClient.configure("http://127.0.0.1:18789/api");var item=new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_INGOT);var model=Catalog.MODELS.stream().filter(m->m.kind().equals("phone")).findFirst().orElseThrow();item.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal(model.id()));mc.player.getInventory().setItem(0,item);mc.gameMode.handleCreativeModeItemAdd(item,36);PhoneClient.open();phase=2;}
        else if(phase==2&&VoiceBridge.api!=null&&!VoiceBridge.api.isDisconnected()&&(legacy?mc.getConnection().getOnlinePlayers().size()>1:PhoneClient.snapshot().contacts().stream().anyMatch(c->c.online()))){
            if(!legacy){var field=PhoneScreen.class.getDeclaredField("data");field.setAccessible(true);check(((com.createfly.vaporworks.PhoneData.Snapshot)field.get(mc.gui.screen())).contacts().stream().anyMatch(c->c.online()),"First open phone receives live presence without reopening menu");}
            check(!CallCompatibility.external()||CallCompatibility.selected().equals("legacy"),"Installed Simple Voice Call engine selected");if(CallCompatibility.external()){var detector=Class.forName("com.yogurt278990.simplevoicecall.phone.PhoneDetector");check(Boolean.TRUE.equals(detector.getMethod("isPhone",net.minecraft.world.item.ItemStack.class).invoke(null,mc.player.getMainHandItem())),"External detector recognizes Vaporworks phone");}PhoneClient.open();Files.writeString(SHARED.resolve(caller?"alice-ready":"bob-ready"),(legacy?"svc:"+mc.player.getUUID():RelayClient.account));if(!caller)mc.gui.setScreen(null);phase=3;
        }else if(phase==3){
            if(caller&&Files.exists(SHARED.resolve("bob-ready"))){String peer=Files.readString(SHARED.resolve("bob-ready"));check(!peer.equals(RelayClient.account),"Distinct player identities");VoiceBridgeCalls.call(peer);phase=4;}
            else if(!caller&&PhoneClient.comms.state.phase().equals("incoming")){check(mc.gui.screen()==null,"Incoming call does not force open phone");var ringing=PhoneClient.class.getDeclaredField("ringing");ringing.setAccessible(true);check(ringing.get(null)!=null,"Ringtone starts with closed phone");PhoneClient.open();check(mc.gui.screen() instanceof PhoneScreen,"Opening phone shows incoming call UI");var buttons=((Screen)mc.gui.screen()).children();check(buttons.stream().anyMatch(w->w instanceof net.minecraft.client.gui.components.AbstractButton b&&b.getMessage().getString().equals("Принять вызов")),"Accept button rendered");capture="call-incoming.png";Files.writeString(SHARED.resolve("incoming"),"ok");phase=4;}
        }else if(phase==4){
            if(!caller&&Files.exists(SHARED.resolve("incoming"))&&ticks%100==0)press(mc,"Принять вызов");
            if(PhoneClient.comms.state.phase().equals("active")){check(VoiceBridge.api.getGroup()!=null&&VoiceBridge.api.getGroup().getName().startsWith(legacy?"C":"VW-"),"Actual SVC group joined after acceptance");check(PhoneClient.snapshot().messages().stream().noneMatch(m->m.body().startsWith(VoiceBridgeCalls.PREFIX)),"Call signalling hidden from chat");Files.writeString(SHARED.resolve(caller?"alice-active":"bob-active"),VoiceBridge.api.getGroup().getId().toString());phase=5;}
        }else if(phase==5&&Files.exists(SHARED.resolve("alice-active"))&&Files.exists(SHARED.resolve("bob-active"))){
            check(Files.readString(SHARED.resolve("alice-active")).equals(Files.readString(SHARED.resolve("bob-active"))),"Both real clients share same voice group");
            if(caller){press(mc,"Завершить вызов");redialAfter=System.currentTimeMillis()+5500;phase=6;}else if(PhoneClient.comms.state.phase().equals("idle")){Files.writeString(SHARED.resolve("bob-ended"),"ok");phase=6;}
        }else if(phase==6){
            if(!caller){Files.writeString(SHARED.resolve("bob-ended"),"ok");phase=7;}
            else if(Files.exists(SHARED.resolve("bob-ended"))&&System.currentTimeMillis()>redialAfter){
                if(!legacy&&!photoSent){Path file=mc.gameDirectory.toPath().resolve("screenshots/call-photo.png");Files.createDirectories(file.getParent());var image=new java.awt.image.BufferedImage(320,180,java.awt.image.BufferedImage.TYPE_INT_RGB);var g=image.createGraphics();g.setColor(java.awt.Color.BLUE);g.fillRect(0,0,320,180);g.setColor(java.awt.Color.WHITE);g.drawString("MAX PHOTO TEST",30,90);g.dispose();javax.imageio.ImageIO.write(image,"png",file.toFile());photo(mc,"call-photo.png",Files.readString(SHARED.resolve("bob-ready")),true);photoSent=true;return;}
                if(!legacy&&!Files.exists(SHARED.resolve("bob-photo")))return;
                VoiceBridgeCalls.call(Files.readString(SHARED.resolve("bob-ready")));phase=7;
            }
        }else if(phase==7){
            if(!caller&&!legacy&&!photoSeen){var photos=PhoneClient.snapshot().messages().stream().filter(m->m.kind().equals("photo")).toList();if(!photos.isEmpty()){photoSeen=true;photo(mc,photos.getLast().ref(),"",false);check(PhoneClient.snapshot().messages().stream().noneMatch(m->m.body().startsWith(PhotoMessages.PREFIX)),"Attachment protocol hidden from MAX");Files.writeString(SHARED.resolve("bob-photo"),"ok");check(true,"Photo sent through GUI and delivered to second real client");}}

            if(!caller&&PhoneClient.comms.state.phase().equals("incoming")){press(mc,"Отклонить вызов");check(PhoneClient.comms.state.phase().equals("idle"),"Decline button ends incoming call");Files.writeString(SHARED.resolve("bob-rejected"),"ok");phase=8;}
            else if(caller&&Files.exists(SHARED.resolve("bob-rejected"))&&PhoneClient.comms.state.phase().equals("idle")){check(true,"Caller receives declined call");phase=8;}
        }else if(phase==8&&ticks%40==0){
            if(!caller){Files.writeString(result,"PASS: two real clients: ringtone with closed phone, incoming UI, accept button joins actual SVC group, hidden signalling, hangup and decline buttons\n");done=true;mc.stop();}
            else if((legacy?mc.getConnection().getOnlinePlayers().size()==1:PhoneClient.snapshot().contacts().stream().noneMatch(c->c.online()))){Files.writeString(result,"PASS: two real clients: accepted SVC group, remote decline, immediate offline presence after peer disconnect\n");done=true;mc.stop();}
        }
    }catch(Throwable e){ClientMod.LOG.error("CALL CHECK failed",e);try{Files.writeString(result,"FAIL: "+e);}catch(Exception ignored){}done=true;mc.stop();}}
}
