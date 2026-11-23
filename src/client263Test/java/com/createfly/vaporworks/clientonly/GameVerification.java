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
    private int snusCameraFrames;
    private int brokenBadShader,brokenBadFrames;
    private Path result;private RelayGameVerification relay;private boolean ping;
    @Override public void onInitializeClient(){ClientTickEvents.END_CLIENT_TICK.register(this::tick);}
    private void command(Minecraft mc,String s){mc.player.connection.sendCommand(s);}
    private void check(boolean condition,String label){if(!condition)throw new AssertionError(label);ClientMod.LOG.info("CLIENT GAME CHECK: {}",label);}
    private static String capture;
    private void screenshot(Minecraft mc,String name){capture=name;}
    public static void captureFrame(){if(capture==null)return;String name=capture;capture=null;var mc=Minecraft.getInstance();net.minecraft.client.Screenshot.grab(mc.gameDirectory,name,mc.gameRenderer.mainRenderTarget(),1,c->ClientMod.LOG.info("GAME CHECK screenshot: {}",c.getString()));}
    private void verifyRenamedModels(Minecraft mc)throws Exception{
        int checked=0;
        for(var model:Catalog.MODELS){
            if(Catalog.external(model)||!java.util.Set.of("emitter","pod","mod","phone","boombox","hose","visual_token").contains(model.kind())&&!model.powered())continue;
            var item=new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_INGOT);var originalModel=item.get(net.minecraft.core.component.DataComponents.ITEM_MODEL);
            item.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,Component.literal(model.alias()));
            check(ClientMod.device(item)!=null,"Renamed ingot recognized: "+model.id());
            for(var context:new net.minecraft.world.item.ItemDisplayContext[]{net.minecraft.world.item.ItemDisplayContext.GUI,net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND}){
                var state=new net.minecraft.client.renderer.item.ItemStackRenderState();mc.getItemModelResolver().updateForLiving(state,item,context,mc.player);
                boolean own=false;var textures=new java.util.TreeSet<String>();
                for(var field:state.getClass().getDeclaredFields())if(field.getType()==net.minecraft.client.renderer.item.ItemStackRenderState.LayerRenderState[].class){
                    field.setAccessible(true);Object[] layers=(Object[])field.get(state);
                    for(Object object:layers)if(object instanceof net.minecraft.client.renderer.item.ItemStackRenderState.LayerRenderState layer)
                        for(var quad:ModelTestQuads.all(layer)){
                            var texture=quad.materialInfo().sprite().contents().name();textures.add(texture.toString());if(texture.getNamespace().equals("vaporworks"))own=true;
                        }
                }
                check(own,"Actual model texture "+model.id()+" / "+context+": "+textures);checked++;
                check(java.util.Objects.equals(item.get(net.minecraft.core.component.DataComponents.ITEM_MODEL),originalModel),"Server item model component unchanged: "+model.id());
            }
        }
        check(checked>50,"Compatibility pack verified "+checked+" item/context combinations");
    }
    private void verifyBrokenBadModels(Minecraft mc)throws Exception{
        check(com.createfly.vaporworks.effects.RenamedItems.entries().size()==12,"Embedded Broken Bad all 12 presets without external mod");
        try(var stream=GameVerification.class.getResourceAsStream("/assets/vaporfx/renames.json")){
            var entries=com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonArray();
            int checked=0;
            for(var entry:entries){var model=entry.getAsJsonObject();String id=model.get("id").getAsString();
                var item=new net.minecraft.world.item.ItemStack(model.get("base").getAsString().equals("potion")?net.minecraft.world.item.Items.POTION:model.get("base").getAsString().equals("glass_bottle")?net.minecraft.world.item.Items.GLASS_BOTTLE:net.minecraft.world.item.Items.PAPER);
                if(item.is(net.minecraft.world.item.Items.POTION))item.set(net.minecraft.core.component.DataComponents.POTION_CONTENTS,new net.minecraft.world.item.alchemy.PotionContents(net.minecraft.world.item.alchemy.Potions.WATER));
                item.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,Component.literal(id));
                var original=item.get(net.minecraft.core.component.DataComponents.ITEM_MODEL);
                for(var context:new net.minecraft.world.item.ItemDisplayContext[]{net.minecraft.world.item.ItemDisplayContext.GUI,net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND}){
                    var state=new net.minecraft.client.renderer.item.ItemStackRenderState();mc.getItemModelResolver().updateForLiving(state,item,context,mc.player);
                    boolean own=false;var textures=new java.util.TreeSet<String>();
                    for(var field:state.getClass().getDeclaredFields())if(field.getType()==net.minecraft.client.renderer.item.ItemStackRenderState.LayerRenderState[].class){
                        field.setAccessible(true);for(Object object:(Object[])field.get(state))if(object instanceof net.minecraft.client.renderer.item.ItemStackRenderState.LayerRenderState layer)
                            for(var quad:ModelTestQuads.all(layer)){var texture=quad.materialInfo().sprite().contents().name();textures.add(texture.toString());if(texture.getNamespace().equals("vaporfx"))own=true;}
                    }
                    check(own,"Broken Bad actual model "+id+" / "+context+": "+textures);
                    check(java.util.Objects.equals(original,item.get(net.minecraft.core.component.DataComponents.ITEM_MODEL)),"Broken Bad real stack unchanged: "+id);checked++;
                }
            }
            check(checked==36,"Broken Bad all 12 models in 3 contexts");
        }
    }
    private static ServerData verificationServer(){
        var server=new ServerData("Vanilla verification","127.0.0.1:25589",ServerData.Type.OTHER);
        server.setResourcePackStatus(ServerData.ServerPackStatus.ENABLED);
        return server;
    }
    private void tick(Minecraft mc){
        if(stopping)return;if(result==null){result=mc.gameDirectory.toPath().resolve("verification.txt");try{Files.deleteIfExists(result);}catch(Exception e){throw new RuntimeException(e);}}ticks++;age++;if(ticks%200==0)ClientMod.LOG.info("CHECK phase={} screen={}",phase,mc.gui.screen());mc.options.pauseOnLostFocus=false;
        if(ticks==1){org.lwjgl.sdl.SDLVideo.SDL_HideWindow(mc.getWindow().handle());}
        try{
            if(phase==0&&ticks>80&&mc.gui.screen()!=null&&mc.gui.screen().getClass().getName().equals("xaero.lib.client.gui.GuiUpdateAll"))mc.gui.setScreen(new TitleScreen());
            if(phase==0&&mc.gui.screen() instanceof AccessibilityOnboardingScreen)mc.gui.setScreen(new TitleScreen());
            if(mc.gui.screen() instanceof net.minecraft.client.gui.screens.DeathScreen&&mc.player!=null){mc.player.respawn();phase=1;age=0;return;}
            if(ticks>2600)throw new AssertionError("Timed out in phase "+phase+" screen="+mc.gui.screen());
            if(phase==0&&ticks==40&&mc.gui.screen() instanceof TitleScreen)mc.gui.setScreen(new net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen(new TitleScreen()));
            if(Boolean.getBoolean("vaporworks.verify.swapchain")&&phase==1&&age<100&&age%2==0)
                org.lwjgl.sdl.SDLVideo.SDL_SetWindowSize(mc.getWindow().handle(),age%4==0?1024:1280,age%4==0?640:800);
            if(phase==0&&ticks==45&&Boolean.getBoolean("vaporworks.verify.swapchain"))verifySwapchainTransition(mc);
            if(phase==0&&ticks>50&&(mc.gui.screen() instanceof TitleScreen||mc.gui.screen() instanceof net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen)){
                String requiredPack=System.getProperty("vaporworks.verify.resourcePack");
                if(requiredPack!=null)check(mc.getResourcePackRepository().getSelectedIds().contains(requiredPack),"User resource pack is actually loaded: "+requiredPack);
                check(BuiltInRegistries.ITEM.keySet().stream().noneMatch(k->k.getNamespace().equals("vaporworks")),"No custom item registry entries");
                check(BuiltInRegistries.BLOCK.keySet().stream().noneMatch(k->k.getNamespace().equals("vaporworks")),"No custom block registry entries");
                ConnectScreen.startConnecting(new TitleScreen(),mc,ServerAddress.parseString("127.0.0.1:25589"),verificationServer(),false,null);phase=1;age=0;
            }else if(phase==1&&mc.player!=null&&mc.level!=null&&age>100){
                if(Boolean.getBoolean("vaporworks.verify.snusOnly")){
                    if(mc.gui.screen()!=null)return;
                    mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);mc.options.screenEffectScale().set(1d);
                    command(mc,"difficulty peaceful");command(mc,"gamemode survival");command(mc,"tp @s 0.5 -60 3.5 180 15");
                    command(mc,"item replace entity @s weapon.mainhand with minecraft:iron_ingot[minecraft:custom_name='visual_token_007']");phase=15;age=0;return;
                }
                relay=new RelayGameVerification();relay.start(mc.gameDirectory.toPath().resolve("relay-fixture"));
                command(mc,"difficulty peaceful");command(mc,"gamemode survival");command(mc,"experience add @s 100 levels");command(mc,"time set day");command(mc,"weather clear");command(mc,"tp @s 0.5 -60 3.5 180 15");
                command(mc,"setblock 0 -60 1 minecraft:anvil");command(mc,"setblock -2 -60 1 minecraft:brewing_stand");
                command(mc,"kill @e[type=minecraft:item_frame]");
                command(mc,"summon minecraft:item_frame -1.5 -60 0.5 {block_pos:[I;-2,-60,0],Facing:1b,Fixed:1b,Item:{id:\"minecraft:iron_ingot\",count:1,components:{\"minecraft:custom_name\":\"vessel_003 | Мята | 20W\"}}}");
                command(mc,"item replace entity @s weapon.mainhand with minecraft:iron_ingot[minecraft:custom_name='XROS 4 | Мята | 18W']");phase=2;age=0;
            }else if(phase==2&&age>60){
                check(ClientMod.device(mc.player.getMainHandItem())!=null,"Vanilla server supplies renamed ingot recognized as device");
                verifyRenamedModels(mc);verifyBrokenBadModels(mc);
                mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,new BlockHitResult(new Vec3(.5,-59.5,1.5),Direction.UP,new BlockPos(0,-60,1),false));phase=3;age=0;
            }else if(phase==3&&mc.gui.screen() instanceof AnvilScreen anvil&&age>20){
                check(anvil.children().stream().filter(w->w instanceof EditBox).count()==2,"Anvil contains name field and model search");
                var cells=anvil.children().stream().filter(w->w instanceof RenameModelButton).map(w->(RenameModelButton)w).toList();
                check(cells.size()>=6&&cells.stream().allMatch(w->((AbstractWidget)w).visible&&!w.preview.isEmpty()),"Anvil grid displays real model previews");
                var first=cells.getFirst().preview.getHoverName().getString();
                var next=anvil.children().stream().filter(w->w instanceof Button b&&b.getMessage().getString().equals(">")).map(w->(Button)w).findFirst().orElseThrow();next.onPress(null);
                check(!first.equals(cells.getFirst().preview.getHoverName().getString()),"Anvil next page changes model previews");
                var previous=anvil.children().stream().filter(w->w instanceof Button b&&b.getMessage().getString().equals("<")).map(w->(Button)w).findFirst().orElseThrow();previous.onPress(null);
                check(first.equals(cells.getFirst().preview.getHoverName().getString()),"Anvil previous page restores previews");
                var toggle=anvil.children().stream().filter(w->w instanceof Button b&&b.getMessage().getString().startsWith("Vaporworks")).map(w->(Button)w).findFirst().orElseThrow();toggle.onPress(null);
                check(cells.stream().noneMatch(w->((AbstractWidget)w).visible),"Anvil catalog collapses");toggle.onPress(null);
                check(cells.stream().allMatch(w->((AbstractWidget)w).visible),"Anvil catalog reopens");screenshot(mc,"00-anvil-catalog.png");
                mc.gameMode.handleContainerInput(anvil.getMenu().containerId,30,0,ContainerInput.PICKUP,mc.player);
                mc.gameMode.handleContainerInput(anvil.getMenu().containerId,0,0,ContainerInput.PICKUP,mc.player);phase=4;age=0;
            }else if(phase==4&&age>20&&mc.gui.screen() instanceof AnvilScreen anvil){
                var search=anvil.children().stream().filter(w->w instanceof EditBox).map(w->(EditBox)w).filter(w->w.getMessage().getString().contains("Поиск предмета")).findFirst().orElseThrow();search.setValue("");anvil.setFocused(search);
                for(char c:"emitter_202".toCharArray())anvil.charTyped(new net.minecraft.client.input.CharacterEvent(c));
                check(search.getValue().equals("emitter_202"),"Anvil model search accepts keyboard text independently of name field");
                anvil.keyPressed(TestKeys.event(com.mojang.blaze3d.platform.InputConstants.KEY_BACKSPACE));
                check(search.getValue().equals("xros_"),"Anvil model search receives editing keys");
                anvil.charTyped(new net.minecraft.client.input.CharacterEvent('4'));
                var apply=anvil.children().stream().filter(w->w instanceof Button b&&b.getMessage().getString().equals("Подставить имя")).map(w->(Button)w).findFirst().orElseThrow();check(apply.active,"Anvil picker enabled for real iron ingot");
                var cell=anvil.children().stream().filter(w->w instanceof RenameModelButton b&&((AbstractWidget)b).visible).map(w->(RenameModelButton)w).findFirst().orElseThrow();((Button)cell).onPress(null);
                expected=anvil.children().stream().filter(w->w instanceof EditBox&&w!=search).map(w->((EditBox)w).getValue()).findFirst().orElseThrow();
                check(Catalog.parse(expected)!=null&&Catalog.parse(expected).model().id().equals("emitter_202"),"Picker submits the model selected with keyboard search");phase=5;age=0;
            }else if(phase==5&&age>30&&mc.gui.screen() instanceof AnvilScreen anvil){
                check(!anvil.getMenu().getSlot(2).getItem().isEmpty(),"Vanilla server accepts picker rename and creates output");
                anvil.slotChanged(anvil.getMenu(),0,anvil.getMenu().getSlot(2).getItem());
                check(anvil.children().stream().filter(w->w instanceof EditBox).map(w->((EditBox)w).getValue()).anyMatch(expected::equals),"Anvil editing preserves raw model, flavor and watt codec behind translated hover name");
                var d=ClientMod.device(anvil.getMenu().getSlot(2).getItem());check(d!=null&&d.name().equals(expected),"Output retains model, flavor and watts on server: expected="+expected+", actual="+(d==null?"null":d.name()));
                screenshot(mc,"01-anvil-picker.png");phase=6;age=0;
            }else if(phase==6&&age>20&&mc.gui.screen() instanceof AnvilScreen anvil){
                mc.gameMode.handleContainerInput(anvil.getMenu().containerId,2,0,ContainerInput.PICKUP,mc.player);mc.gameMode.handleContainerInput(anvil.getMenu().containerId,30,0,ContainerInput.PICKUP,mc.player);anvil.onClose();phase=7;age=0;
            }else if(phase==7&&age>40){
                check(ClientMod.device(mc.player.getMainHandItem()).name().equals(expected),"Renamed device survives container close with server inventory authoritative");
                check(!HookahMarkers.markers.isEmpty(),"Vanilla item-frame marker selects brewing-stand vessel");
                mc.options.keyUse.setDown(true);check(ClientSmoke.interceptUse(mc),"Client intercepts renamed-device use");phase=8;age=0;
            }else if(phase==8&&age==30){mc.options.keyUse.setDown(false);}
            else if(phase==8&&age>42){
                check(HookahMarkers.extracted>0&&HookahMarkers.rendered>0&&HookahMarkers.hidden>0,"Hookah model actually renders and vanilla stand geometry is hidden");
                check(!ClientSmoke.drawing(),"Release finishes client puff");screenshot(mc,"02-smoke-vessel.png");phase=9;age=0;
            }else if(phase==9&&age==1){command(mc,"item replace entity @s weapon.mainhand with minecraft:iron_ingot[minecraft:custom_name='Трубка']");}
            else if(phase==9&&age==20){
                var hose=ClientMod.device(mc.player.getMainHandItem());check(hose!=null&&!hose.model().powered()&&hose.watts()==0,"Hose has no watts");
                mc.hitResult=BlockHitResult.miss(mc.player.getEyePosition(),Direction.UP,mc.player.blockPosition());
                mc.options.keyUse.setDown(true);ClientSmoke.interceptUse(mc);check(!ClientSmoke.drawing(),"Unconnected hose cannot smoke");mc.options.keyUse.setDown(false);
                mc.hitResult=new BlockHitResult(new Vec3(-1.5,-59.5,1.5),Direction.UP,new BlockPos(-2,-60,1),false);
                ClientSmoke.interceptUse(mc);check(HookahHoses.connected(mc.player,InteractionHand.MAIN_HAND)!=null,"Right click connects hose");
                check(!HookahHoses.ends(new BlockPos(-2,-60,1),0).isEmpty(),"Connected hose mesh has hand endpoint");
                mc.hitResult=BlockHitResult.miss(mc.player.getEyePosition(),Direction.UP,mc.player.blockPosition());
            }
            else if(phase==9&&age==23){mc.options.keyUse.setDown(true);ClientSmoke.interceptUse(mc);check(ClientSmoke.drawing(),"Connected hose draws near vessel");}
            else if(phase==9&&age==40){screenshot(mc,"07-hose-first-person.png");mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);}
            else if(phase==9&&age==47){screenshot(mc,"08-hose-third-person.png");mc.options.keyUse.setDown(false);mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);command(mc,"tp @s 12 -60 3.5");}
            else if(phase==9&&age==65){check(HookahHoses.connected(mc.player,InteractionHand.MAIN_HAND)==null,"Hose rejects distance beyond six blocks");mc.options.keyUse.setDown(true);ClientSmoke.interceptUse(mc);check(!ClientSmoke.drawing(),"Distant hose cannot smoke");mc.options.keyUse.setDown(false);command(mc,"tp @s 0.5 -60 3.5 135 12");command(mc,"item replace entity @s weapon.mainhand with minecraft:iron_ingot[minecraft:custom_name='"+expected+"']");relay.request("message","Привет из внешнего relay");}
            else if(phase==9&&age>100){check(RelayClient.messages().asList().stream().anyMatch(e->e.getAsJsonObject().get("body").getAsString().equals("Привет из внешнего relay")),"Real client receives and caches signed peer message through HTTP relay");
                RelayClient.message(relay.account(),"Ответ из Minecraft");
                screenshot(mc,"05-vessel.png");mc.gui.setScreen(new MaxScreen());phase=10;age=0;}
            else if(phase==10&&age>20){check(relay.received("Ответ из Minecraft"),"Real client sends signed message to relay peer");screenshot(mc,"03-max.png");mc.gui.setScreen(new MusicScreen());phase=11;age=0;}
            else if(phase==11&&age>20){screenshot(mc,"04-boombox.png");mc.gui.setScreen(null);command(mc,"save-all");phase=12;age=0;}
            else if(phase==12&&age>20){
                mc.disconnectWithSavingScreen();phase=13;age=0;
            }else if(phase==13&&age>60){ConnectScreen.startConnecting(new TitleScreen(),mc,ServerAddress.parseString("127.0.0.1:25589"),verificationServer(),false,null);phase=14;age=0;}
            else if(phase==14&&mc.player!=null&&mc.gui.screen()==null&&!HookahMarkers.markers.isEmpty()&&age>80){
                var d=ClientMod.device(mc.player.getMainHandItem());check(d!=null&&d.name().equals(expected),"Model, flavor and watts survive reconnect to vanilla server");
                command(mc,"item replace entity @s weapon.mainhand with minecraft:iron_ingot[minecraft:custom_name='Трубка']");phase=141;age=0;
            }else if(phase==141&&age>60){
                check(HookahHoses.connected(mc.player,InteractionHand.MAIN_HAND)!=null,"Hose connection survives rejoining vanilla server");
                check(HookahHoses.smoke(mc.player,InteractionHand.MAIN_HAND,ClientMod.device(mc.player.getMainHandItem())).flavor().id().equals("mint"),"Hose takes flavor from connected vessel");
                command(mc,"item replace entity @s weapon.mainhand with minecraft:iron_ingot[minecraft:custom_name='visual_token_007']");phase=15;age=0;
            }else if(phase==15&&age>30){
                check(ClientMod.device(mc.player.getMainHandItem()).model().kind().equals("visual_token"),"Renamed vanilla ingot selects visual_token model");
                check(mc.player.getActiveEffects().isEmpty(),"No server potion effects before visual_token");
                mc.options.keyUse.setDown(true);check(ClientSmoke.interceptUse(mc),"Client intercepts visual_token use");phase=16;age=0;
            }else if(phase==16&&age==8){mc.options.keyUse.setDown(false);}
            else if(phase==16&&age>12){
                check(ClientVisualToken.remaining()==0,"Short visual_token use cancels without activating visual effect");
                mc.options.keyUse.setDown(true);check(ClientSmoke.interceptUse(mc),"Snus can be used after cancellation");phase=17;age=0;
            }else if(phase==17&&age==30){mc.options.keyUse.setDown(false);}
            else if(phase==17&&age==75){
                check(ClientVisualToken.remaining()>500&&ClientVisualToken.strength()>0,"Held visual_token activates fading 30 second cosmetic effect");
                check(ClientVisualToken.renderedFrames>0,"Real post-processing shader executed");
                double preference=mc.options.screenEffectScale().get();mc.options.screenEffectScale().set(0d);
                check(ClientVisualToken.strength()==0,"Screen effects accessibility setting disables cosmetic shader");check(ClientVisualToken.feedback(mc).contains("отключены"),"Disabled effects explain invisible visual_token");mc.options.screenEffectScale().set(preference);
                check(mc.player.getActiveEffects().isEmpty(),"Snus grants no gameplay status effects");
                check(mc.player.getMainHandItem().getCount()==1&&ClientMod.device(mc.player.getMainHandItem()).model().id().equals("visual_token_007"),"Snus leaves server inventory unchanged");
                check(!ClientSmoke.drawing(),"Snus does not create a emitter draw");
                screenshot(mc,"06-visual_token-post-effect.png");
            }else if(phase==17&&age==80){
                snusCameraFrames=ClientVisualToken.renderedFrames;mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
                check(ClientVisualToken.strength()>0,"Snus stays active in rear F5 camera");phase=171;age=0;
            }else if(phase==171&&age>10&&ClientVisualToken.renderedFrames>snusCameraFrames){
                check(ClientVisualToken.strength()>0,"Snus shader executes in rear F5 camera");screenshot(mc,"09-visual_token-f5-back.png");
                snusCameraFrames=ClientVisualToken.renderedFrames;mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
                check(ClientVisualToken.strength()>0,"Snus stays active in front F5 camera");phase=172;age=0;
            }else if(phase==172&&age>10&&ClientVisualToken.renderedFrames>snusCameraFrames){
                check(ClientVisualToken.strength()>0,"Snus shader executes in front F5 camera");screenshot(mc,"10-visual_token-f5-front.png");
                mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);phase=17;age=101;
            }else if((phase==171||phase==172)&&age>200){
                throw new AssertionError("No rendered visual_token frame in F5 camera "+mc.options.getCameraType());
            }else if(phase==17&&age>ClientVisualToken.DURATION+ClientVisualToken.USE_TICKS+5){
                check(ClientVisualToken.remaining()==0&&ClientVisualToken.strength()==0,"Snus post effect expires on its own");
                check(mc.player.getActiveEffects().isEmpty(),"No gameplay effects after cosmetic visual_token expires");
                phase=18;age=0;
            }else if(phase==18){
                if(age==1){
                    var state=new com.createfly.vaporworks.effects.VisualState();
                    if(brokenBadShader<3)state.consume(brokenBadShader,25,1200);
                    else if(brokenBadShader<6){state.consume(brokenBadShader-3,25,1200);state.ticks=2500;}
                    else if(brokenBadShader==6){state.consumeExposure(20);state.ticks=2401;}
                    else {state.consumeExposure(100);state.ticks=switch(brokenBadShader){case 7->620;case 8->900;default->1800;};
                        float strength=state.visualStrength();
                        check(brokenBadShader==7?strength>0&&strength<.01f:brokenBadShader==8?strength>.49f&&strength<.51f:strength==1,"Progressive aftereffect stage "+brokenBadShader+" strength="+strength);
                    }
                    com.createfly.vaporworks.effects.VisualEffectsClient.state=state;
                    VisualEffectSettings.set(1);brokenBadFrames=com.createfly.vaporworks.effects.VisualEffectsClient.renderedFrames;
                }
                if(age<20)return;
                check(com.createfly.vaporworks.effects.VisualEffectsClient.renderedFrames>brokenBadFrames,"Embedded Broken Bad real shader pass "+brokenBadShader);
                check(mc.player.getActiveEffects().isEmpty(),"Broken Bad shader has no server status effects");
                screenshot(mc,"11-effects-shader-"+brokenBadShader+".png");
                if(++brokenBadShader<10){age=0;return;}
                com.createfly.vaporworks.effects.VisualEffectsClient.state=new com.createfly.vaporworks.effects.VisualState();
                command(mc,"item replace entity @s weapon.mainhand with minecraft:glass_bottle[minecraft:custom_name='charged_vessel']");
                command(mc,"item replace entity @s weapon.offhand with minecraft:flint_and_steel");phase=19;age=0;
            }else if(phase==19&&age==20){
                mc.options.keyUse.setDown(true);
                check(com.createfly.vaporworks.effects.ClientUse.intercept(mc),"Embedded empty_vessel use intercepted locally");
                check(com.createfly.vaporworks.effects.ClientUse.isDrawing(mc.player.getMainHandItem()),"Lighting starts empty_vessel animation");
            }else if(phase==19&&age==50){mc.options.keyUse.setDown(false);com.createfly.vaporworks.effects.ClientUse.release(mc);
                check(com.createfly.vaporworks.effects.VisualEffectsClient.state.tolerance[1]>=13&&com.createfly.vaporworks.effects.VisualEffectsClient.state.tolerance[1]<=26,"Completed empty_vessel draw applies herbal dose");
                check(mc.player.getMainHandItem().is(net.minecraft.world.item.Items.GLASS_BOTTLE)&&mc.player.getMainHandItem().getCount()==1,"Bong does not consume vanilla bottle");
                check(mc.player.getOffhandItem().getDamageValue()==0,"Bong does not damage lighter");
                screenshot(mc,"12-embedded-empty_vessel.png");
                command(mc,"item replace entity @s weapon.mainhand with minecraft:potion[minecraft:custom_name='recovery_kit',minecraft:potion_contents={potion:'minecraft:water'}]");
            }else if(phase==19&&age>100){
                check(com.createfly.vaporworks.effects.ClientUse.intercept(mc),"Embedded recovery kit use intercepted");
                check(com.createfly.vaporworks.effects.VisualEffectsClient.state.tolerance[1]>0,"Recovery kit without cloud authorization does not clear dependence");
                check(mc.player.getMainHandItem().getCount()==1&&mc.player.getActiveEffects().isEmpty(),"Recovery kit no consumption or gameplay effects");
                Files.writeString(result,Boolean.getBoolean("vaporworks.verify.snusOnly")?"PASS: visual_token hold/cancel, real shader in first person and both F5 views, intensity setting, no status effects/inventory changes, expiration\n":"PASS: vanilla-server, anvil rename, smoke, vessel render, MAX HTTP, reconnect, visual_token hold/cancel, real shader, no status effects/inventory changes, 30s expiration\n");stopping=true;if(relay!=null)relay.close();mc.stop();
            }
        }catch(Throwable e){
            ClientMod.LOG.error("CLIENT GAME CHECK FAILED phase="+phase,e);try{Files.writeString(result,"FAIL phase="+phase+": "+e+"\n");}catch(Exception ignored){}stopping=true;if(relay!=null)relay.close();mc.stop();
        }
    }
    /** Recreates the exact invalid swap-chain index from the user's crash, without submitting it to the GPU. */
    private void verifySwapchainTransition(Minecraft mc)throws Exception{
        var renderer=Class.forName("net.vulkanmod.vulkan.Renderer");
        var index=renderer.getDeclaredField("imageIndex");index.setAccessible(true);
        int previous=index.getInt(null);
        long deferred=VulkanTextureUploads.deferredUploads;
        try{
            index.setInt(null,32649);
            // Vanilla calls this same path before rendering a frame during world/server transitions.
            for(int i=0;i<30;i++)mc.getTextureManager().tick();
            check(VulkanTextureUploads.deferredUploads>deferred,"Texture animations defer invalid swapchain index 32649");
        }finally{index.setInt(null,previous);}
        long recovered=VulkanTextureUploads.recoveredFrames;
        index.setInt(null,32639);
        check(mc.gameRenderer.mainRenderTarget().getColorTexture()!=null,"Main target recovers invalid image 32639 before frame clear");
        check(VulkanTextureUploads.recoveredFrames==recovered+1,"Vulkan frame recreated exactly once");
        check(mc.gameRenderer.mainRenderTarget().getColorTextureView()!=null,"Recovered color texture view is available");
        recovered=VulkanTextureUploads.recoveredFrames;
        index.setInt(null,32550);
        int stackPointer=org.lwjgl.system.MemoryStack.stackGet().getPointer();
        org.lwjgl.system.MemoryStack.stackPush(); // beginFrame's stack scope, cancelled by the guard
        var callback=new org.spongepowered.asm.mixin.injection.callback.CallbackInfo("beginFrame",true);
        var guard=java.util.Arrays.stream(renderer.getDeclaredMethods()).filter(m->m.getName().endsWith("vaporworks$restartUnacquiredFrame")).findFirst().orElseThrow();
        guard.setAccessible(true);guard.invoke(renderer.getMethod("getInstance").invoke(null),callback);
        check(callback.isCancelled(),"Invalid acquired image cancels outer beginFrame before main pass");
        check(VulkanTextureUploads.recoveredFrames==recovered+1,"Acquire failure recreates frame exactly once");
        check(org.lwjgl.system.MemoryStack.stackGet().getPointer()==stackPointer,"Cancelled frame releases its native stack scope");
        int actual=index.getInt(null);
        Object chain=renderer.getMethod("getSwapChain").invoke(renderer.getMethod("getInstance").invoke(null));
        int count=((java.util.List<?>)chain.getClass().getMethod("getImages").invoke(chain)).size();
        check(actual>=0&&actual<count,"Recovered image was acquired within real swapchain bounds");
    }
}
