package com.createfly.vaporworks.clientonly;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.multiplayer.*;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.phys.*;
import java.nio.file.*;

/** Drives only this isolated test client. Uses real vanilla container packets and captures its own frames. */
public final class GameVerification implements ClientModInitializer {
    private int ticks,phase,age,attempts;private String expected;private boolean stopping;
    private Path result;private RelayGameVerification relay;private boolean ping;
    @Override public void onInitializeClient(){ClientTickEvents.END_CLIENT_TICK.register(this::tick);}
    private void command(Minecraft mc,String s){mc.player.connection.sendCommand(s);}
    private void check(boolean condition,String label){if(!condition)throw new AssertionError(label);ClientMod.LOG.info("CLIENT GAME CHECK: {}",label);}
    private void screenshot(Minecraft mc,String name){net.minecraft.client.Screenshot.grab(mc.gameDirectory,name,mc.gameRenderer.mainRenderTarget(),1,c->ClientMod.LOG.info("GAME CHECK screenshot: {}",c.getString()));}
    private void tick(Minecraft mc){
        if(stopping)return;if(result==null)result=mc.gameDirectory.toPath().resolve("verification.txt");ticks++;age++;
        if(ticks==1)org.lwjgl.sdl.SDLVideo.SDL_HideWindow(mc.getWindow().handle());
        try{
            if(mc.gui.screen() instanceof net.minecraft.client.gui.screens.DeathScreen&&mc.player!=null){mc.player.respawn();phase=1;age=0;return;}
            if(ticks>2600)throw new AssertionError("Timed out in phase "+phase+" screen="+mc.gui.screen());
            if(phase==0&&ticks>50&&mc.gui.screen() instanceof TitleScreen){
                check(BuiltInRegistries.ITEM.keySet().stream().noneMatch(k->k.getNamespace().equals("vaporworks")),"No custom item registry entries");
                check(BuiltInRegistries.BLOCK.keySet().stream().noneMatch(k->k.getNamespace().equals("vaporworks")),"No custom block registry entries");
                ConnectScreen.startConnecting(new TitleScreen(),mc,ServerAddress.parseString("127.0.0.1:25589"),new ServerData("Vanilla verification","127.0.0.1:25589",ServerData.Type.OTHER),false,null);phase=1;age=0;
            }else if(phase==1&&mc.player!=null&&mc.level!=null&&age>100){
                relay=new RelayGameVerification();relay.start(mc.gameDirectory.toPath().resolve("relay-fixture"));
                command(mc,"difficulty peaceful");command(mc,"gamemode survival");command(mc,"experience add @s 100 levels");command(mc,"time set day");command(mc,"weather clear");command(mc,"tp @s 0.5 -60 3.5 180 15");
                command(mc,"setblock 0 -60 1 minecraft:anvil");command(mc,"setblock -2 -60 1 minecraft:brewing_stand");
                command(mc,"kill @e[type=minecraft:item_frame]");
                command(mc,"summon minecraft:item_frame -1.5 -60 0.5 {Facing:1b,Fixed:1b,Item:{id:\"minecraft:iron_ingot\",count:1,components:{\"minecraft:custom_name\":\"royal_hookah | Мята | 20W\"}}}");
                command(mc,"item replace entity @s weapon.mainhand with minecraft:iron_ingot[minecraft:custom_name='XROS 4 | Мята | 18W']");phase=2;age=0;
            }else if(phase==2&&age>60){
                check(ClientMod.device(mc.player.getMainHandItem())!=null,"Vanilla server supplies renamed ingot recognized as device");
                mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,new BlockHitResult(new Vec3(.5,-59.5,1.5),Direction.UP,new BlockPos(0,-60,1),false));phase=3;age=0;
            }else if(phase==3&&mc.gui.screen() instanceof AnvilScreen anvil&&age>20){
                check(anvil.children().stream().filter(w->w instanceof EditBox).count()==2,"Anvil contains name field and model search");
                mc.gameMode.handleContainerInput(anvil.getMenu().containerId,30,0,ContainerInput.PICKUP,mc.player);
                mc.gameMode.handleContainerInput(anvil.getMenu().containerId,0,0,ContainerInput.PICKUP,mc.player);phase=4;age=0;
            }else if(phase==4&&age>20&&mc.gui.screen() instanceof AnvilScreen anvil){
                var search=anvil.children().stream().filter(w->w instanceof EditBox).map(w->(EditBox)w).filter(w->w.getMessage().getString().contains("Vaporworks")).findFirst().orElseThrow();search.setValue("");anvil.setFocused(search);
                for(char c:"xros_4".toCharArray())anvil.charTyped(new net.minecraft.client.input.CharacterEvent(c));
                check(search.getValue().equals("xros_4"),"Anvil model search accepts keyboard text independently of name field");
                anvil.keyPressed(new net.minecraft.client.input.KeyEvent(8,8,0));
                check(search.getValue().equals("xros_"),"Anvil model search receives editing keys");
                anvil.charTyped(new net.minecraft.client.input.CharacterEvent('4'));
                var apply=anvil.children().stream().filter(w->w instanceof Button b&&b.getMessage().getString().equals("Подставить имя")).map(w->(Button)w).findFirst().orElseThrow();check(apply.active,"Anvil picker enabled for real iron ingot");apply.onPress(null);
                expected=anvil.children().stream().filter(w->w instanceof EditBox&&w!=search).map(w->((EditBox)w).getValue()).findFirst().orElseThrow();
                check(Catalog.parse(expected)!=null&&Catalog.parse(expected).model().id().equals("xros_4"),"Picker submits the model selected with keyboard search");phase=5;age=0;
            }else if(phase==5&&age>30&&mc.gui.screen() instanceof AnvilScreen anvil){
                check(!anvil.getMenu().getSlot(2).getItem().isEmpty(),"Vanilla server accepts picker rename and creates output");
                var d=ClientMod.device(anvil.getMenu().getSlot(2).getItem());check(d!=null&&d.name().equals(expected),"Output retains model, flavor and watts on server: expected="+expected+", actual="+(d==null?"null":d.name()));
                screenshot(mc,"01-anvil-picker.png");phase=6;age=0;
            }else if(phase==6&&age>20&&mc.gui.screen() instanceof AnvilScreen anvil){
                mc.gameMode.handleContainerInput(anvil.getMenu().containerId,2,0,ContainerInput.PICKUP,mc.player);mc.gameMode.handleContainerInput(anvil.getMenu().containerId,30,0,ContainerInput.PICKUP,mc.player);anvil.onClose();phase=7;age=0;
            }else if(phase==7&&age>40){
                check(ClientMod.device(mc.player.getMainHandItem()).name().equals(expected),"Renamed device survives container close with server inventory authoritative");
                check(!HookahMarkers.markers.isEmpty(),"Vanilla item-frame marker selects brewing-stand hookah");
                mc.options.keyUse.setDown(true);check(ClientSmoke.interceptUse(mc),"Client intercepts renamed-device use");phase=8;age=0;
            }else if(phase==8&&age==30){mc.options.keyUse.setDown(false);}
            else if(phase==8&&age>42){
                check(HookahMarkers.extracted>0&&HookahMarkers.rendered>0&&HookahMarkers.hidden>0,"Hookah model actually renders and vanilla stand geometry is hidden");
                check(!ClientSmoke.drawing(),"Release finishes client puff");screenshot(mc,"02-smoke-hookah.png");phase=9;age=0;
            }else if(phase==9&&age==1){command(mc,"tp @s 0.5 -60 3.5 135 12");relay.request("message","Привет из внешнего relay");}
            else if(phase==9&&age>30){check(RelayClient.messages().asList().stream().anyMatch(e->e.getAsJsonObject().get("body").getAsString().equals("Привет из внешнего relay")),"Real client receives and caches signed peer message through HTTP relay");
                RelayClient.message(relay.account(),"Ответ из Minecraft");
                screenshot(mc,"05-hookah.png");mc.gui.setScreen(new MaxScreen());phase=10;age=0;}
            else if(phase==10&&age>20){check(relay.received("Ответ из Minecraft"),"Real client sends signed message to relay peer");screenshot(mc,"03-max.png");mc.gui.setScreen(new MusicScreen());phase=11;age=0;}
            else if(phase==11&&age>20){screenshot(mc,"04-boombox.png");mc.gui.setScreen(null);command(mc,"save-all");phase=12;age=0;}
            else if(phase==12&&age>20){
                mc.disconnectWithSavingScreen();phase=13;age=0;
            }else if(phase==13&&age>60){ConnectScreen.startConnecting(new TitleScreen(),mc,ServerAddress.parseString("127.0.0.1:25589"),new ServerData("Vanilla verification","127.0.0.1:25589",ServerData.Type.OTHER),false,null);phase=14;age=0;}
            else if(phase==14&&mc.player!=null&&age>80){
                var d=ClientMod.device(mc.player.getMainHandItem());check(d!=null&&d.name().equals(expected),"Model, flavor and watts survive reconnect to vanilla server");
                Files.writeString(result,"PASS: vanilla-server connect, zero custom items/blocks, actual anvil rename, client smoke, hookah marker, MAX signed HTTP receive/send, music screen, reconnect persistence\n");stopping=true;if(relay!=null)relay.close();mc.stop();
            }
        }catch(Throwable e){
            ClientMod.LOG.error("CLIENT GAME CHECK FAILED phase="+phase,e);try{Files.writeString(result,"FAIL phase="+phase+": "+e+"\n");}catch(Exception ignored){}stopping=true;if(relay!=null)relay.close();mc.stop();
        }
    }
}
