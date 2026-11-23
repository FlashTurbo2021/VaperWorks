package com.createfly.vaporworks.clientonly;
import com.createfly.vaporworks.client.PhoneScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import java.nio.file.*;
import java.lang.reflect.*;
public final class MusicVerification implements ClientModInitializer {
 int ticks,phase,age;boolean done;PhoneScreen phone;Path result;static String capture;
 public void onInitializeClient(){ClientTickEvents.END_CLIENT_TICK.register(this::tick);}
 static void check(boolean value,String text){if(!value)throw new AssertionError(text);ClientMod.LOG.info("MUSIC CHECK: {}",text);}
 static Object get(Object o,String name)throws Exception{var f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);}
 static void set(Object o,String name,Object value)throws Exception{var f=o.getClass().getDeclaredField(name);f.setAccessible(true);f.set(o,value);}
 void go(String app)throws Exception{var m=phone.getClass().getDeclaredMethod("goNow",String.class);m.setAccessible(true);m.invoke(phone,app);}
 void press(String label){for(var w:((Screen)phone).children())if(w instanceof AbstractButton b&&b.getMessage().getString().equals(label)){check(b.active,"Enabled: "+label);b.onPress(null);return;}throw new AssertionError("Missing "+label);}
 void next(){phase++;age=0;}
 public static void captureFrame(){if(capture==null)return;var mc=Minecraft.getInstance();net.minecraft.client.Screenshot.grab(mc.gameDirectory,capture,mc.gameRenderer.mainRenderTarget(),1,c->{});capture=null;}
 private void verifyPhoneColor(Minecraft mc,ItemStack handset)throws Exception{
 var action=com.createfly.vaporworks.client.PhoneClient.class.getDeclaredMethod("action",PhoneScreen.class,String.class,String.class,String.class,int.class);action.setAccessible(true);
 for(int color:new int[]{0xc82040,0xffffff}){
 action.invoke(null,phone,"paint","","",color);
 var state=new net.minecraft.client.renderer.item.ItemStackRenderState();
 mc.getItemModelResolver().updateForLiving(state,handset,net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,mc.player);
 Object[] layers=null;for(var f:state.getClass().getDeclaredFields())if(f.getType()==net.minecraft.client.renderer.item.ItemStackRenderState.LayerRenderState[].class){f.setAccessible(true);layers=(Object[])f.get(state);}
 boolean found=false;if(layers!=null)for(Object layer:layers)if(layer!=null)for(var f:layer.getClass().getDeclaredFields())if(f.getType()==int[].class){f.setAccessible(true);int[] tints=(int[])f.get(layer);if(tints!=null&&tints.length>0&&(tints[0]&0xffffff)==color)found=true;}
 check(found,"Phone model receives RGB "+Integer.toHexString(color));
 check(!handset.has(DataComponents.CUSTOM_MODEL_DATA),"Painting does not modify server item components");
 var path=com.createfly.vaporworks.client.PhoneClient.class.getDeclaredField("ledgerPath");path.setAccessible(true);path.set(null,null);
 check(com.createfly.vaporworks.client.PhoneClient.modelColor()==color,"Phone paint survives settings reload");
 }
 }
 void tick(Minecraft mc){if(done)return;ticks++;age++;mc.options.pauseOnLostFocus=false;
 try{
 if(result==null){result=mc.gameDirectory.toPath().resolve("verification.txt");Files.deleteIfExists(result);}
 if(ticks==1)org.lwjgl.sdl.SDLVideo.SDL_ShowWindow(mc.getWindow().handle());
 if(ticks>3000)throw new AssertionError("Timeout phase "+phase);
 if(phase==0&&mc.gui.screen() instanceof AccessibilityOnboardingScreen)mc.gui.setScreen(new TitleScreen());
 if(phase==0&&ticks>50&&mc.gui.screen() instanceof TitleScreen){ConnectScreen.startConnecting(new TitleScreen(),mc,ServerAddress.parseString("127.0.0.1:25589"),new ServerData("Music verification","127.0.0.1:25589",ServerData.Type.OTHER),false,null);next();}
 else if(phase==1&&mc.player!=null&&age>50){
 var model=Catalog.MODELS.stream().filter(m->m.kind().equals("boombox")).findFirst().orElseThrow();var box=new ItemStack(Items.IRON_INGOT);box.set(DataComponents.CUSTOM_NAME,Component.literal(model.id()));mc.player.getInventory().setItem(10,box);
 check(!BoomboxCarry.stack(mc.player).isEmpty(),"Inventory boombox rests on shoulder");mc.player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,box);check(BoomboxCarry.stack(mc.player).isEmpty(),"Held boombox hides shoulder copy");mc.player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,ItemStack.EMPTY);
 var handset=new ItemStack(Items.IRON_INGOT);handset.set(DataComponents.CUSTOM_NAME,Component.literal("samsung"));mc.player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,handset);
 phone=new PhoneScreen(com.createfly.vaporworks.client.PhoneClient.snapshot());mc.gui.setScreen(phone);verifyPhoneColor(mc,handset);set(phone,"locked",false);go("discs");press("+");check(get(phone,"app").equals("discwrite"),"Plus opens import page");
 byte[] pcm=new byte[48000*2*3];for(int i=0;i<pcm.length/2;i++){short s=(short)(Math.sin(i*2*Math.PI*440/48000)*2000);pcm[2*i]=(byte)s;pcm[2*i+1]=(byte)(s>>8);}var format=new javax.sound.sampled.AudioFormat(48000,16,1,true,false);Path wav=mc.gameDirectory.toPath().resolve("import-test.wav");try(var in=new javax.sound.sampled.AudioInputStream(new java.io.ByteArrayInputStream(pcm),format,pcm.length/2)){javax.sound.sampled.AudioSystem.write(in,javax.sound.sampled.AudioFileFormat.Type.WAVE,wav.toFile());}((Screen)phone).onFilesDrop(java.util.List.of(wav));var nameBox=(EditBox)get(phone,"discName");nameBox.setValue("MORGENSHTERN");
 var metric=nameBox.getClass().getDeclaredMethod("width",String.class);metric.setAccessible(true);
 int nameWidth=(int)metric.invoke(nameBox,"MORGENSHTERN");
 check(nameWidth==mc.font.width(Component.literal("MORGENSHTERN").withStyle(style->style.withFont(new net.minecraft.network.chat.FontDescription.Resource(net.minecraft.resources.Identifier.fromNamespaceAndPath("vaporworks","phone"))))),"Caret uses the rendered phone font metrics");
 nameBox.onClick(new net.minecraft.client.input.MouseButtonEvent(nameBox.getX()+nameWidth,nameBox.getY()+4,new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,0)),false);
 check(nameBox.getCursorPosition()=="MORGENSHTERN".length(),"Click at rendered track end places caret after final N");
 nameBox.setValue("Проверка библиотеки");capture="music-import.png";next();
 }else if(phase==2&&age>15){press("Добавить в библиотеку");next();}
 else if(phase==3&&age>15&&get(phone,"app").equals("discs")){var tracks=MusicLibrary.local().tracks();check(mc.gui.screen()==phone,"Library stays visible in phone");check(!tracks.isEmpty(),"Import returns saved library");var t=tracks.getLast();check(t.title().equals("Проверка библиотеки"),"Custom title persists");check(BoomboxAudio.frame()==null,"Import does not autoplay");capture="music-library.png";BoomboxAudio.load(MusicLibrary.local().file(t),t.title());next();}
 else if(phase==4&&age>20&&BoomboxAudio.status.equals("Готово")){BoomboxAudio.toggle();check(BoomboxAudio.frame()!=null,"Library WAV plays through carried boombox");var paint=com.createfly.vaporworks.client.PhoneClient.class.getDeclaredMethod("action",PhoneScreen.class,String.class,String.class,String.class,int.class);paint.setAccessible(true);paint.invoke(null,phone,"boomboxcontrol","strapcolor","",0x20c860);
 var carry=BoomboxCarry.stack(mc.player);var state=new net.minecraft.client.renderer.item.ItemStackRenderState();mc.getItemModelResolver().updateForLiving(state,carry,net.minecraft.world.item.ItemDisplayContext.FIXED,mc.player);check(BoomboxVisual.strapColor(state)==0xff20c860,"Shoulder render state captures selected strap color");
 var view=BoomboxCarry.view(mc.player);check(view.on()&&!view.paused()&&view.amplitude()>0&&view.title().equals("Проверка библиотеки"),"Display and speaker animation use actual playing track");
 mc.player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,ItemStack.EMPTY);mc.player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,ItemStack.EMPTY);mc.player.connection.sendCommand("item replace entity @s weapon.mainhand with air");mc.player.connection.sendCommand("item replace entity @s weapon.offhand with air");mc.options.fov().set(30);if(!mc.gui.hud.isHidden())mc.gui.hud.toggle();mc.player.connection.sendCommand("time set day");mc.player.connection.sendCommand("weather clear");mc.player.setXRot(0);mc.player.setYRot(0);mc.gui.setScreen(null);mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);capture="music-shoulder.png";next();}
 else if(phase==5&&age==15){capture="music-shoulder-clear.png";}
 else if(phase==5&&age==20){mc.player.setYRot(65);mc.player.yBodyRot=65;mc.player.yHeadRot=65;}
 else if(phase==5&&age==25){capture="music-shoulder-side.png";}
 else if(phase==5&&age>40){BoomboxAudio.stop();Files.writeString(result,"PASS: phone library plus/import/save, no autoplay, persistent title, WAV playback with carried boombox; shoulder hidden in hand, avatar layer renders, colored strap and live display/speaker state\n");done=true;mc.stop();}
 }catch(Throwable e){ClientMod.LOG.error("MUSIC CHECK FAILED",e);try{Files.writeString(result,"FAIL: "+e);}catch(Exception ignored){}done=true;mc.stop();}}
}
