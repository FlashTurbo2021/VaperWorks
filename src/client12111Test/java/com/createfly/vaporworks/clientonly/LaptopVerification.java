package com.createfly.vaporworks.clientonly;
import com.createfly.vaporworks.client.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
public final class LaptopVerification implements ClientModInitializer {
    private int profileIndex;private net.minecraft.world.entity.decoration.ItemFrame frame;private String account;private int ticks,phase,age,index;private boolean done;private PhoneScreen screen;private static String capture;
    private static final String[] NAMES={"Ноутбук","Laptop","Старый ноутбук","Old Laptop"};
    public void onInitializeClient(){ClientTickEvents.END_CLIENT_TICK.register(System.getenv("VAPORWORKS_FOLD_PREVIEW")==null?this::tick:this::foldPreviewTick);}
    private void foldPreviewTick(Minecraft mc){
        if(done)return;mc.options.pauseOnLostFocus=false;
        try{
            if(++ticks>240&&screen==null&&(mc.screen instanceof TitleScreen||mc.screen instanceof AccessibilityOnboardingScreen)){
                var data=new com.createfly.vaporworks.PhoneData.Snapshot(false,"screenshot",0,0,List.of(),List.of(),List.of(),"",0,0,0,0,0,0,0,false,100,0,0,0,true,0,0,0,0);
                screen=new PhoneScreen(data,LaptopDevices.LAPTOP);set(get(screen,"theme"),"laptopExpanded",false);
                mc.setScreen(new Screen(Component.literal("Laptop fold preview")){
                    protected void init(){screen.init(width,height);}
                    public void render(net.minecraft.client.gui.GuiGraphics g,int x,int y,float delta){screen.render(g,-10000,-10000,delta);}
                    public void renderBackground(net.minecraft.client.gui.GuiGraphics g,int x,int y,float delta){}
                });
                set(screen,"openedAt",System.currentTimeMillis()-2000);age=0;ClientMod.LOG.info("FOLD PREVIEW opened");
            }
            if(screen!=null){age++;
                if(age==40)capture="laptop-toggle-compact.png";
                if(age==50)toggleFoldByMouse();
                if(age==90)capture="laptop-toggle-expanded.png";
                if(age==100)toggleFoldByMouse();
                if(age==125){check(!(boolean)get(get(screen,"theme"),"laptopExpanded"),"Round trip restores compact position");capture="laptop-toggle-returned.png";}
                if(age>145){Files.writeString(mc.gameDirectory.toPath().resolve("fold-verification.txt"),"PASS: physical external button compact -> expanded -> compact, app preserved, no close\n");done=true;mc.stop();}
            }
        }catch(Throwable e){ClientMod.LOG.error("FOLD PREVIEW failed",e);done=true;mc.stop();}
    }
    private static Object get(Object o,String key)throws Exception{var f=o.getClass().getDeclaredField(key);f.setAccessible(true);return f.get(o);}
    private static void set(Object o,String key,Object value)throws Exception{var f=o.getClass().getDeclaredField(key);f.setAccessible(true);f.set(o,value);}
    private static void go(PhoneScreen s,String app)throws Exception{var m=s.getClass().getDeclaredMethod("goNow",String.class);m.setAccessible(true);m.invoke(s,app);}
    private void check(boolean ok,String text){if(!ok)throw new AssertionError(text);ClientMod.LOG.info("LAPTOP CHECK: {}",text);}
    private void next(){phase++;age=0;}
    public static void captureFrame(){if(capture==null)return;String name=capture;capture=null;var mc=Minecraft.getInstance();net.minecraft.client.Screenshot.grab(mc.gameDirectory,name,mc.getMainRenderTarget(),1,c->{});}
    private void models(Minecraft mc)throws Exception{
        for(var profile:LaptopDevices.profiles())check(Catalog.MODELS.stream().anyMatch(m->m.id().equals(profile.id())&&Catalog.external(m)&&Catalog.baseItem(m).equals("minecraft:iron_ingot")),"Computer present in rename menu: "+profile.id());
        for(String icon:new String[]{"search","wifi","power","edge","photos","settings","groove","explorer","store","people","soltaire","aurora"})check(mc.getResourceManager().getResource(net.minecraft.resources.Identifier.fromNamespaceAndPath("vaporworks","textures/gui/desktop/"+icon+".png")).isPresent(),"Desktop texture exists: "+icon);
        for(String name:NAMES){var stack=new ItemStack(Items.IRON_INGOT);stack.set(DataComponents.CUSTOM_NAME,Component.literal(name));var original=stack.get(DataComponents.ITEM_MODEL);
            check(LaptopDevices.isLaptop(stack)&&LaptopDevices.available(LaptopDevices.model(stack)),"KSEPS laptop recognized: "+name);
            for(var context:ItemDisplayContext.values()){
                var state=new net.minecraft.client.renderer.item.ItemStackRenderState();mc.getItemModelResolver().updateForLiving(state,stack,context,mc.player);boolean found=false;
                for(var f:state.getClass().getDeclaredFields())if(f.getType()==net.minecraft.client.renderer.item.ItemStackRenderState.LayerRenderState[].class){f.setAccessible(true);for(Object layer:(Object[])f.get(state))if(layer instanceof net.minecraft.client.renderer.item.ItemStackRenderState.LayerRenderState l)for(var quad:l.prepareQuadList())if(quad.sprite().contents().name().toString().startsWith("vaporworks:item/portable/"))found=true;}
                check(found,"KSEPS actual baked texture: "+name+" / "+context);
                check(Objects.equals(original,stack.get(DataComponents.ITEM_MODEL))&&stack.get(DataComponents.CUSTOM_NAME).getString().equals(name),"Server stack unchanged");
            }
            var wrong=new ItemStack(Items.PAPER);wrong.set(DataComponents.CUSTOM_NAME,Component.literal(name));check(!LaptopDevices.isLaptop(wrong),"Wrong base rejected");
        }
    }
    private void click(String label)throws Exception{
        net.minecraft.client.gui.components.AbstractButton target=null;
        for(var widget:((Screen)screen).children())if(widget instanceof net.minecraft.client.gui.components.AbstractButton button&&button.getMessage().getString().equals(label))target=button;
        check(target!=null,"Desktop control exists: "+label);
        var method=screen.getClass().getDeclaredMethod("phoneScale");method.setAccessible(true);float scale=(float)method.invoke(screen);
        int left=(int)get(screen,"left"),top=(int)get(screen,"top"),pw=(int)get(screen,"pw"),ph=(int)get(screen,"ph");
        double x=((Screen)screen).width/2d+(target.getX()+target.getWidth()/2d-left-pw/2d)*scale;
        var offset=screen.getClass().getDeclaredMethod("hardwareOffset");offset.setAccessible(true);double y=((Screen)screen).height/2d+(target.getY()+target.getHeight()/2d-top-ph/2d-(int)offset.invoke(screen))*scale;
        var event=new net.minecraft.client.input.MouseButtonEvent(x,y,new net.minecraft.client.input.MouseButtonInfo(0,0));
        check(((Screen)screen).mouseClicked(event,false),"Physical mouse click handled: "+label);((Screen)screen).mouseReleased(event);
    }
    private net.minecraft.client.gui.components.EditBox search(){for(var child:((Screen)screen).children())if(child instanceof net.minecraft.client.gui.components.EditBox edit)return edit;throw new AssertionError("No search field");}
    private static Object prop(Object value,String name)throws Exception{var m=value.getClass().getDeclaredMethod(name);m.setAccessible(true);return m.invoke(value);}
    private void localClick(double x,double y)throws Exception{var scaleMethod=screen.getClass().getDeclaredMethod("phoneScale");scaleMethod.setAccessible(true);float scale=(float)scaleMethod.invoke(screen);var offset=screen.getClass().getDeclaredMethod("hardwareOffset");offset.setAccessible(true);double sx=((Screen)screen).width/2d+(x-(int)get(screen,"left")-(int)get(screen,"pw")/2d)*scale,sy=((Screen)screen).height/2d+(y-(int)get(screen,"top")-(int)get(screen,"ph")/2d-(int)offset.invoke(screen))*scale;var e=new net.minecraft.client.input.MouseButtonEvent(sx,sy,new net.minecraft.client.input.MouseButtonInfo(0,0));check(((Screen)screen).mouseClicked(e,false),"Hardware click accepted");((Screen)screen).mouseReleased(e);}
    private void toggleFoldByMouse()throws Exception{
        Object hw=get(screen,"hardware"),theme=get(screen,"theme");boolean before=(boolean)get(theme,"laptopExpanded");Object app=get(screen,"app");
        var bx=screen.getClass().getDeclaredMethod("foldButtonX");bx.setAccessible(true);
        var by=screen.getClass().getDeclaredMethod("foldButtonY");by.setAccessible(true);
        var bw=screen.getClass().getDeclaredMethod("foldButtonWidth");bw.setAccessible(true);
        var event=new net.minecraft.client.input.MouseButtonEvent((int)bx.invoke(screen)+(int)bw.invoke(screen)/2d,(int)by.invoke(screen)+17,new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,0));
        check(screen.mouseClicked(event,false),"External button receives physical click");screen.mouseReleased(event);
        check((boolean)get(theme,"laptopExpanded")!=before,"External button changes laptop position");
        check(get(screen,"app").equals(app)&&(long)get(screen,"closingAt")==0,"Folding preserves app and does not close laptop");
    }
    private void hardwareLocalClick(double x,double y)throws Exception{
        Object hw=get(screen,"hardware");var depth=hw.getClass().getDeclaredMethod("deckDepth");depth.setAccessible(true);
        int origin=(int)get(hw,"originY");localClick(x,origin+(y-origin)*(float)depth.invoke(hw));
    }
    private void hardwareKey(String label)throws Exception{Object hw=get(screen,"hardware");for(Object hit:(java.util.List<?>)get(hw,"hits"))if(prop(prop(hit,"key"),"en").equals(label)){hardwareLocalClick((int)prop(hit,"x")+(int)prop(hit,"w")/2d,(int)prop(hit,"y")+10);return;}throw new AssertionError("Missing hardware key: "+label);}
    private void tick(Minecraft mc){if(done)return;ticks++;age++;mc.options.pauseOnLostFocus=false;
        try{
            if(ticks==1){if(!net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("vulkanmod"))org.lwjgl.glfw.GLFW.glfwSwapInterval(0);}
            if(age>2400)throw new AssertionError("Timeout phase "+phase);
            if(phase==0&&mc.screen instanceof AccessibilityOnboardingScreen)mc.setScreen(new TitleScreen());
            if(phase==0&&ticks>50&&mc.screen instanceof TitleScreen){ConnectScreen.startConnecting(new TitleScreen(),mc,ServerAddress.parseString("127.0.0.1:25589"),new ServerData("Laptop test","127.0.0.1:25589",ServerData.Type.OTHER),false,null);next();}
            else if(phase==1&&mc.player!=null&&mc.level!=null&&mc.screen==null&&age>60){models(mc);mc.player.connection.sendCommand("gamemode creative");next();}
            else if(phase==2&&age>10){mc.setScreen(null);String hand=index%2==0?"mainhand":"offhand";mc.player.connection.sendCommand("item replace entity @s weapon.mainhand with air");mc.player.connection.sendCommand("item replace entity @s weapon.offhand with air");mc.player.connection.sendCommand("item replace entity @s weapon."+hand+" with iron_ingot[custom_name='"+NAMES[index]+"']");next();}
            else if(phase==3&&age>30){check(ClientSmoke.interceptUse(mc),"Right click recognizes "+NAMES[index]);check(mc.screen instanceof PhoneScreen,"Shared application screen opened");screen=(PhoneScreen)mc.screen;account=PhoneClient.snapshot().self();check(screen.isLaptop(),"Laptop layout selected");set(screen,"locked",false);go(screen,"home");check((int)get(screen,"pw")>(int)get(screen,"ph"),"Wide screen persists after unlock");next();}
            else if(phase==4&&age>20){check(mc.screen==screen,"Laptop remains open in either hand");capture="laptop-"+index+"-home.png";next();}
            else if(phase==5&&age>15){go(screen,"settings");Object panel=get(screen,"scrollPanel");var list=(net.minecraft.client.gui.components.AbstractWidget)panel;var headers=(java.util.List<?>)get(panel,"headers");check(!headers.isEmpty(),"Effect sliders belong to settings scroll content");check(list.mouseScrolled(list.getX()+30,list.getY()+30,0,-8),"Wheel over effects scrolls settings");Object position=get(panel,"position");check((double)get(position,"target")>0,"Settings scroll offset advances");set(position,"offset",get(position,"target"));var place=panel.getClass().getDeclaredMethod("positionHeaders");place.setAccessible(true);place.invoke(panel);check(((net.minecraft.client.gui.components.AbstractWidget)headers.getFirst()).getY()<list.getY(),"Effects move above viewport when settings scroll");capture="laptop-"+index+"-settings.png";next();}
            else if(phase==6&&age>15){go(screen,"max");check((int)get(screen,"pw")==760,"MAX keeps wide layout");capture="laptop-"+index+"-max.png";next();}
            else if(phase==7&&age>15){go(screen,"discs");capture="laptop-"+index+"-music.png";next();}
            else if(phase==8&&age>15){click("Развернуть окно");check((int)get(screen,"pw")==640,"Restore window reduces app bounds");capture="laptop-"+index+"-restored.png";next();}
            else if(phase==9&&age>25){check((boolean)get(screen,"laptopRestored"),"Restored window state persists");click("Развернуть окно");check((int)get(screen,"pw")==760,"Maximize restores app bounds");click("Закрыть окно");check(get(screen,"app").equals("home"),"Window close returns to Windows desktop");click("Пуск");check((boolean)get(screen,"laptopStart"),"Start menu opens by transformed mouse click");capture="laptop-"+index+"-start.png";next();}
            else if(phase==10&&age>15){
                net.minecraft.client.gui.components.EditBox search=null;for(var child:((Screen)screen).children())if(child instanceof net.minecraft.client.gui.components.EditBox edit)search=edit;check(search!=null,"Start search field exists");
                var entries=screen.getClass().getDeclaredMethod("desktopEntries");entries.setAccessible(true);search.setValue("Макс");check(((java.util.List<?>)entries.invoke(screen)).equals(java.util.List.of("max")),"Start search filters apps");search.setValue("no_such_app_123");check(((java.util.List<?>)entries.invoke(screen)).isEmpty(),"Empty search results handled");search.setValue("");
                click("Питание");check((boolean)get(screen,"laptopPower"),"Power menu opens");check(((Screen)screen).children().stream().anyMatch(w->w instanceof net.minecraft.client.gui.components.AbstractButton b&&b.getMessage().getString().equals("Закрыть ноутбук")),"Close laptop is inside Start power menu");capture="laptop-"+index+"-power.png";next();}
            else if(phase==11&&age>25){if(!(boolean)get(screen,"laptopStart"))click("Пуск");click("Питание");click("Макс");check(get(screen,"app").equals("max"),"Start menu launches MAX");go(screen,"home");click("Пуск");click("Питание");click("Закрыть ноутбук");check((long)get(screen,"closingAt")>0,"Start power closes laptop");set(screen,"closingAt",System.currentTimeMillis()-510);capture="laptop-"+index+"-closing.png";if(++index<NAMES.length){phase=2;age=0;}else{next();}}
            else if(phase==12&&age>10){mc.setScreen(null);mc.player.connection.sendCommand("item replace entity @s weapon.mainhand with iron_ingot[custom_name='samsung']");next();}
            else if(phase==13&&age>30){PhoneClient.open();screen=(PhoneScreen)mc.screen;check(!screen.isLaptop(),"Phone retains its own interface");check((int)get(screen,"pw")==236,"Phone portrait dimensions unchanged");check(PhoneClient.snapshot().self().equals(account),"Phone and laptop share the account");capture="phone-regression-portrait.png";next();}
            else if(phase==14&&age>20){mc.setScreen(null);mc.player.connection.sendCommand("item replace entity @s weapon.mainhand with air");mc.player.connection.sendCommand("item replace entity @s weapon.offhand with air");next();}
            else if(phase==15&&age>20){frame=new net.minecraft.world.entity.decoration.ItemFrame(mc.level,mc.player.blockPosition(),net.minecraft.core.Direction.SOUTH);var stack=new ItemStack(Items.IRON_INGOT);stack.set(DataComponents.CUSTOM_NAME,Component.literal("Laptop"));frame.setItem(stack);mc.level.addEntity(frame);mc.hitResult=new net.minecraft.world.phys.EntityHitResult(frame);check(ClientSmoke.interceptUse(mc),"Frame laptop intercepts right click with empty hands");screen=(PhoneScreen)mc.screen;set(screen,"locked",false);go(screen,"home");next();}
            else if(phase==16&&age>25){check(mc.screen==screen&&(long)get(screen,"closingAt")==0,"Framed laptop remains open without held device");capture="laptop-frame-settings.png";go(screen,"settings");frame.setItem(ItemStack.EMPTY);next();}
            else if(phase==17&&age>15){check(mc.screen!=screen||(long)get(screen,"closingAt")>0,"Removing framed laptop closes its screen");frame.discard();mc.hitResult=null;next();}
            else if(phase==18&&age>20){mc.setScreen(null);mc.player.connection.sendCommand("item replace entity @s weapon.mainhand with iron_ingot[custom_name='Laptop']");next();}
            else if(phase==19&&age>20){PhoneClient.openComputer(mc.player.getMainHandItem());screen=(PhoneScreen)mc.screen;set(screen,"openedAt",System.currentTimeMillis()-100);capture="laptop-opening.png";next();}
            else if(phase==20&&age==2){set(screen,"openedAt",System.currentTimeMillis()-300);capture="laptop-opening-desktop.png";}
            else if(phase==20&&age>15){set(screen,"openedAt",System.currentTimeMillis()-1000);toggleFoldByMouse();toggleFoldByMouse();capture="laptop-keyboard.png";click("Пуск");var edit=search();localClick(edit.getX()+10,edit.getY()+10);((Screen)screen).keyPressed(new net.minecraft.client.input.KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_Q,0,0));((Screen)screen).charTyped(new net.minecraft.client.input.CharacterEvent('q',0));((Screen)screen).keyReleased(new net.minecraft.client.input.KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_Q,0,0));check(edit.getValue().equals("q"),"Physical keyboard types into application");check(((java.util.Map<?,?>)get(get(screen,"hardware"),"pressed")).containsKey(com.mojang.blaze3d.platform.InputConstants.KEY_Q),"Physical key animates hardware");next();}
            else if(phase==21&&age>10){check(search().getValue().equals("q"),"Focus and input survive search rebuild");hardwareKey("Backspace");hardwareKey("EN / RU");hardwareKey("q");next();}
            else if(phase==22&&age>10){check(search().getValue().equals("й"),"Virtual keyboard types Russian through actual mouse clicks");hardwareKey("Caps");hardwareKey("q");next();}
            else if(phase==23&&age>10){check(search().getValue().equals("йЙ"),"Caps affects virtual letters");Object hw=get(screen,"hardware");set(hw,"cursorX",259d);set(hw,"cursorY",454d);hardwareLocalClick((int)get(hw,"originX")+300,(int)get(hw,"originY")+421);check(!(boolean)get(screen,"laptopStart"),"Touchpad click controls Windows Start");next();}
            else if(phase==24&&age>10){
                if(profileIndex>=LaptopDevices.profiles().size()-2){phase=27;age=0;return;}
                var profile=LaptopDevices.profiles().get(profileIndex+2);var item=new ItemStack(Items.IRON_INGOT);item.set(DataComponents.CUSTOM_NAME,Component.literal(profile.brand()+" "+(profile.android()?"Android":"Windows")+" Tablet"));check(LaptopDevices.profile(item).equals(profile),"English tablet alias: "+profile.id());item.set(DataComponents.CUSTOM_NAME,Component.literal("Планшет "+profile.brand()+" "+(profile.android()?"Android":"Windows")));check(LaptopDevices.profile(item).equals(profile),"Russian tablet alias: "+profile.id());check(LaptopDevices.available(profile.model()),"Bundled tablet model: "+profile.id());
                var state=new net.minecraft.client.renderer.item.ItemStackRenderState();mc.getItemModelResolver().updateForLiving(state,item,ItemDisplayContext.GUI,mc.player);check(!state.isEmpty(),"Tablet model baked: "+profile.id());screen=new PhoneScreen(PhoneClient.snapshot(),profile);mc.setScreen(screen);check(get(screen,"hardware")==null,"Tablet has no keyboard deck");check(screen.computerId().equals(profile.id()),"Brand and OS select profile");next();}
            else if(phase==25&&age>15){capture="tablet-"+screen.computerId()+".png";phase=28;age=0;}
            else if(phase==28&&age==2){go(screen,"relaysettings");check(mc.screen==screen,"Relay settings stay inside device interface");check(((Screen)screen).children().stream().anyMatch(c->c instanceof net.minecraft.client.gui.components.AbstractWidget w&&w.getMessage().getString().equals("Сохранить")),"Relay save control available");capture="relay-settings-"+screen.computerId()+".png";}
            else if(phase==28&&age>5){go(screen,"settings");phase=26;age=0;}
            else if(phase==26&&age>15){capture="tablet-settings-"+screen.computerId()+".png";profileIndex++;phase=24;age=0;}
            else if(phase==27&&age>20){
                profileIndex=0;phase=29;age=0;
            }
            else if(phase==29&&age>5){
                screen=profileIndex==0?new PhoneScreen(PhoneClient.snapshot()):new PhoneScreen(PhoneClient.snapshot(),LaptopDevices.profiles().stream().filter(p->profileIndex==1?!p.tablet():p.tablet()).findFirst().orElseThrow());
                mc.setScreen(screen);set(screen,"locked",false);set(screen,"openedAt",System.currentTimeMillis()-2000);
                var launch=screen.getClass().getDeclaredMethod("launchApp",String.class);launch.setAccessible(true);Object theme=get(screen,"theme");((java.util.Set<String>)get(theme,"installed")).remove("doom");launch.invoke(screen,"doom");check(get(screen,"app").equals("market"),"Uninstalled DOOM requires store installation");((java.util.Set<String>)get(theme,"installed")).add("doom");launch.invoke(screen,"doom");next();
            }
            else if(phase==30&&age>30){
                check(get(screen,"app").equals("doom"),"Installed DOOM launches directly on device "+profileIndex);
                if(profileIndex==1){set(screen,"laptopRestored",true);go(screen,"doom");
                    int x=(int)get(screen,"left")+70,y=(int)get(screen,"top")+12;
                    var scaleMethod=screen.getClass().getDeclaredMethod("phoneScale");scaleMethod.setAccessible(true);float scale=(float)scaleMethod.invoke(screen);
                    var offsetMethod=screen.getClass().getDeclaredMethod("hardwareOffset");offsetMethod.setAccessible(true);
                    double sx=((Screen)screen).width/2d+(x-(int)get(screen,"left")-320)*scale,sy=((Screen)screen).height/2d+(y-(int)get(screen,"top")-180-(int)offsetMethod.invoke(screen))*scale;
                    var event=new net.minecraft.client.input.MouseButtonEvent(sx,sy,new net.minecraft.client.input.MouseButtonInfo(0,0));
                    check(((Screen)screen).mouseClicked(event,false),"Window title receives drag press");
                    ((Screen)screen).mouseDragged(new net.minecraft.client.input.MouseButtonEvent(sx+20*scale,sy+10*scale,event.buttonInfo()),20*scale,10*scale);
                    ((Screen)screen).mouseReleased(event);check((int)get(screen,"windowX")==20&&(int)get(screen,"windowY")==10,"Window follows title-bar drag");
                }
                ((Screen)screen).keyPressed(new net.minecraft.client.input.KeyEvent(298,0,0));
                for(var child:((Screen)screen).children())if(child instanceof net.minecraft.client.gui.components.AbstractButton b&&b.getMessage().getString().equals("Настройки")){b.onPress(null);break;}
                check((boolean)get(screen,"doomFullscreen"),"DOOM fullscreen enabled");
                var sliders=((Screen)screen).children().stream().filter(w->w.getClass().getSimpleName().equals("PhoneDoomSlider")).toList();check(sliders.size()==2,"Volume and sensitivity sliders present");
                for(var child:sliders){var slider=(net.minecraft.client.gui.components.AbstractWidget)child;var e=new net.minecraft.client.input.MouseButtonEvent(slider.getX()+slider.getWidth()/2d,slider.getY()+43,new net.minecraft.client.input.MouseButtonInfo(0,0));check(((Screen)screen).mouseClicked(e,false),"Fullscreen slider accepts physical input");((Screen)screen).mouseReleased(e);}
                Object theme=get(screen,"theme");check((int)get(theme,"doomVolume")>=45&&(int)get(theme,"doomVolume")<=55,"Volume updated from GUI");check((int)get(theme,"doomSensitivity")>180,"Sensitivity updated from GUI");
                capture="doom-fullscreen-settings-"+profileIndex+".png";next();
            }
            else if(phase==31&&age>50){check(get(screen,"doom")!=null&&(long)get(get(screen,"doom"),"frames")>0,"DOOM runtime produces frames");for(var child:((Screen)screen).children())if(child instanceof net.minecraft.client.gui.components.AbstractButton b&&b.getMessage().getString().equals("Играть")){b.onPress(null);break;}check(!(boolean)get(screen,"doomOverlay")&&((Screen)screen).children().isEmpty(),"Play hides fullscreen menu and settings");check(screen.doomMouseCaptured(),"Play captures mouse");
                check(org.lwjgl.glfw.GLFW.glfwGetInputMode(mc.getWindow().handle(),org.lwjgl.glfw.GLFW.GLFW_CURSOR)==org.lwjgl.glfw.GLFW.GLFW_CURSOR_DISABLED,"Native cursor is captured");
                ((Screen)screen).keyPressed(new net.minecraft.client.input.KeyEvent(297,0,0));
                check(!screen.doomMouseCaptured(),"F8 releases mouse");
                check(org.lwjgl.glfw.GLFW.glfwGetInputMode(mc.getWindow().handle(),org.lwjgl.glfw.GLFW.GLFW_CURSOR)==org.lwjgl.glfw.GLFW.GLFW_CURSOR_NORMAL,"Native cursor is released");
                for(var child:((Screen)screen).children())if(child instanceof net.minecraft.client.gui.components.AbstractButton b&&b.getMessage().getString().equals("Управление")){b.onPress(null);break;}
                check((boolean)get(screen,"doomControls"),"Controls help opens");
                ((Screen)screen).keyPressed(new net.minecraft.client.input.KeyEvent(297,0,0));
                check(screen.doomMouseCaptured()&&!(boolean)get(screen,"doomOverlay"),"F8 captures mouse and hides overlay");
                capture="doom-fullscreen-"+profileIndex+".png";if(++profileIndex<3){go(screen,"home");phase=29;age=0;}else{phase=32;age=0;}}
            else if(phase==32&&age>20){Files.writeString(mc.gameDirectory.toPath().resolve("verification.txt"),"PASS: four RU/EN laptop renames, every display context uses KSEPS baked textures, authoritative stacks unchanged, wrong bases rejected, main/offhand right click, Windows 11 desktop, Start power close, window restore/maximize and close tested with actual mouse coordinates; home/settings/MAX/music render; phone portrait UI and shared account regression, empty hand frame interaction and removal, physical/virtual RU keyboard, Caps and touchpad, all ten tablet variants PASS\n");done=true;mc.setScreen(null);mc.stop();}
        }catch(Throwable e){ClientMod.LOG.error("LAPTOP CHECK FAILED phase="+phase,e);try{Files.writeString(mc.gameDirectory.toPath().resolve("verification.txt"),"FAIL: "+e);}catch(Exception ignored){}done=true;mc.stop();}
    }
}
