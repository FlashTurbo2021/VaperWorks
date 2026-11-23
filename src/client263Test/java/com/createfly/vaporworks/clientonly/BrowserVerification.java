package com.createfly.vaporworks.clientonly;
import com.createfly.vaporworks.client.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.world.item.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import java.nio.file.*;
import java.lang.reflect.*;
import java.util.*;
public final class BrowserVerification implements ClientModInitializer {
 int ticks,phase,age,index;boolean done;PhoneScreen phone;Object browser;Path result;static String capture;com.sun.net.httpserver.HttpServer page;
 public void onInitializeClient(){ClientTickEvents.END_CLIENT_TICK.register(this::tick);}
 static Object get(Object o,String n)throws Exception{Field f=o.getClass().getDeclaredField(n);f.setAccessible(true);return f.get(o);}
 static void set(Object o,String n,Object v)throws Exception{Field f=o.getClass().getDeclaredField(n);f.setAccessible(true);f.set(o,v);}
 static Object call(Object o,String n,Class<?>[] types,Object... args)throws Exception{Method m=o.getClass().getDeclaredMethod(n,types);m.setAccessible(true);return m.invoke(o,args);}
 static void check(boolean ok,String text){if(!ok)throw new AssertionError(text);ClientMod.LOG.info("BROWSER CHECK: {}",text);}
 public static void captureFrame(){if(capture==null)return;var mc=Minecraft.getInstance();net.minecraft.client.Screenshot.grab(mc.gameDirectory,capture,mc.gameRenderer.mainRenderTarget(),1,c->{});capture=null;}
 void next(){phase++;age=0;}
 void tick(Minecraft mc){if(done)return;ticks++;age++;mc.options.pauseOnLostFocus=false;
 try{
 if(result==null){result=mc.gameDirectory.toPath().resolve("verification.txt");Files.deleteIfExists(result);}
 if(ticks==1)org.lwjgl.sdl.SDLVideo.SDL_HideWindow(mc.getWindow().handle());
 if(ticks>6500)throw new AssertionError("Timed out phase "+phase);
 if(phase==0&&mc.gui.screen() instanceof AccessibilityOnboardingScreen)mc.gui.setScreen(new TitleScreen());
 if(phase==0&&ticks>50&&mc.gui.screen() instanceof TitleScreen){ConnectScreen.startConnecting(new TitleScreen(),mc,ServerAddress.parseString("127.0.0.1:25589"),new ServerData("Browser test","127.0.0.1:25589",ServerData.Type.OTHER),false,null);next();}
 else if(phase==1&&mc.player!=null&&age>40){
 var item=new ItemStack(Items.IRON_INGOT);item.set(DataComponents.CUSTOM_NAME,Component.literal("samsung"));mc.player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,item);
 phone=new PhoneScreen(PhoneClient.snapshot());mc.gui.setScreen(phone);set(phone,"locked",false);Object theme=get(phone,"theme");((Set<String>)get(theme,"installed")).addAll(List.of("browser","youtube","tiktok","neftgames"));
 page=com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1",0),0);page.createContext("/",e->{byte[] data="<html><body bgcolor='#227744'><h1>Browser frame test</h1><input autofocus value='Input works'></body></html>".getBytes();e.sendResponseHeaders(200,data.length);try(var out=e.getResponseBody()){out.write(data);}});page.start();
 call(phone,"launchApp",new Class[]{String.class},"youtube");browser=get(phone,"browser");next();
 }else if(phase==2&&age>300){if((boolean)get(browser,"pageFrame")){check((long)call(browser,"frames",new Class[]{})>0,"YouTube sends page frames");capture="browser-youtube.png";next();}else if(age>1000)throw new AssertionError("YouTube has no frames: "+call(browser,"status",new Class[]{}));}
 else if(phase==3&&age>30){call(browser,"navigate",new Class[]{String.class},"http://127.0.0.1:"+page.getAddress().getPort()+"/test");next();}
 else if(phase==4&&age>35&&(boolean)get(browser,"pageFrame")){set(browser,"loading",true);check((boolean)get(browser,"pageFrame"),"Ready frame survives loading=true");capture="browser-page-while-loading.png";next();}
 else if(phase==5&&age>25){set(browser,"loading",false);call(phone,"launchApp",new Class[]{String.class},"browser");browser=get(phone,"browser");check((boolean)call(browser,"homePage",new Class[]{}),"Browser home opens after YouTube");call(browser,"navigate",new Class[]{String.class},"http://127.0.0.1:"+page.getAddress().getPort()+"/input");next();}
 else if(phase==6&&age>30&&(boolean)get(browser,"pageFrame")){call(browser,"text",new Class[]{String.class}," Проверка");next();}
 else if(phase==7&&age==15&&index==0){capture="browser-input.png";}
 else if(phase==7&&age>30){String app=index++==0?"tiktok":"neftgames";call(phone,"launchApp",new Class[]{String.class},app);browser=get(phone,"browser");next();}
 else if(phase==8&&age>300&&(boolean)get(browser,"pageFrame")){check((boolean)get(browser,"pageFrame"),"Web app returns frame: "+get(phone,"app"));capture="browser-"+get(phone,"app")+".png";if(index<2){phase=7;age=0;}else next();}
 else if(phase==9&&age>20){Files.writeString(result,"PASS: YouTube, browser home and local page/input, TikTok and NeftGames frames; ready page remains visible with loading=true\n");done=true;page.stop(0);PhoneClient.shutdown();mc.stop();}
 }catch(Throwable e){ClientMod.LOG.error("BROWSER CHECK FAILED phase="+phase,e);try{Files.writeString(result,"FAIL: "+e);}catch(Exception ignored){}done=true;if(page!=null)page.stop(0);PhoneClient.shutdown();mc.stop();}}
}
