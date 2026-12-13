package com.createfly.vaporworks.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;

/** Authenticated loopback bridge to the isolated, CPU-rendered Chromium process. */
final class PhoneBrowser implements AutoCloseable {
    static final int WIDTH=612,HEIGHT=900;
    private static final Identifier TEXTURE=Identifier.fromNamespaceAndPath("vaporworks","phone_browser");
    private volatile boolean closed,failed,loading=true;
    private volatile String status="Запуск браузера…",url="https://www.google.com";
    private record Frame(int width,int height,byte[] pixels){}
    private volatile Frame pending;
    private volatile int viewWidth=WIDTH,viewHeight=HEIGHT;
    private int textureWidth,textureHeight;
    private boolean pageFrame;
    private volatile long waitingSince=System.currentTimeMillis();
    private volatile boolean home=true;
    boolean homePage(){return application.equals("browser")&&home;}
    void home(){home=true;url="";pageFrame=false;pending=null;send(8,o->o.writeBoolean(false));send(12,o->{});}
    private volatile boolean homeChanged;
    boolean takeHomeChanged(){boolean changed=homeChanged;homeChanged=false;return changed;}
    void resize(int w,int h,int pixelScale){if(w==viewWidth&&h==viewHeight)return;viewWidth=w;viewHeight=h;pending=null;pageFrame=false;waitingSince=System.currentTimeMillis();send(11,o->{o.writeInt(w);o.writeInt(h);o.writeDouble(Math.log(pixelScale/2.0)/Math.log(1.2));});}
    private static PhoneBrowser shared;
    private volatile boolean attached=true;
    private String application="browser";
    private final Map<String,String> locations=new HashMap<>();
    private final java.util.concurrent.BlockingQueue<byte[]> commands=new java.util.concurrent.LinkedBlockingQueue<>();
    private final java.util.concurrent.atomic.AtomicReference<byte[]> motion=new java.util.concurrent.atomic.AtomicReference<>();
    static String startUrl(String app) { return switch(app){case "neftgames"->"https://neft.games";case "youtube"->"https://m.youtube.com";case "tiktok"->"https://www.tiktok.com";case "twitch"->"https://www.twitch.tv";case "kick"->"https://kick.com";default->"https://www.google.com";}; }
    static synchronized PhoneBrowser acquire(String app){if(shared!=null&&shared.failed){shared.close();shared=null;}if(shared==null||shared.closed)shared=new PhoneBrowser();shared.attach(app);return shared;}
    static synchronized void prewarm(){if(shared==null||shared.closed){shared=new PhoneBrowser();shared.attached=false;shared.send(8,o->o.writeBoolean(false));}}
    static synchronized void shutdown(){if(shared!=null){shared.close();shared=null;}}
    void detach(){attached=false;motion.set(null);send(8,o->o.writeBoolean(false));}
    private void attach(String app){
        boolean changed=!application.equals(app);if(changed){locations.put(application,url);application=app;pending=null;pageFrame=false;}attached=true;
        send(9,o->{o.writeUTF(app.equals("neftgames")?"neft.games":"");o.writeUTF(app);});
        if(changed&&!app.equals("browser"))navigate(locations.getOrDefault(app,startUrl(app)));
        if(changed&&app.equals("browser"))home();
        send(8,o->o.writeBoolean(!homePage()));
    }
    private volatile long frames;
    private Process process;private ServerSocket server;private Socket socket;private DataOutputStream controls;
    private PhoneSmoothTexture texture;
    PhoneBrowser(){Thread.ofVirtual().name("Phone Chromium bridge").start(this::run);}
    private void run(){
        try{
            Path dir=Minecraft.getInstance().gameDirectory.toPath().resolve("vaporworks/browser");Files.createDirectories(dir.resolve("lib"));
            List<String> libraries;
            try(InputStream in=PhoneBrowser.class.getResourceAsStream("/browser/libraries.txt")){if(in==null)throw new IOException("Missing browser libraries");libraries=new String(in.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8).lines().toList();}
            List<String> paths=new ArrayList<>();paths.add("runtime.jar");for(String lib:libraries)paths.add("lib/"+lib);
            for(String name:paths){Path dest=dir.resolve(name);try(InputStream in=PhoneBrowser.class.getResourceAsStream("/browser/"+name)){if(in==null)throw new IOException("Missing browser resource "+name);byte[] data=in.readAllBytes();if(!Files.exists(dest)||!Arrays.equals(data,Files.readAllBytes(dest)))Files.write(dest,data);}}
            String token=UUID.randomUUID().toString();
            synchronized(this){if(closed)return;server=new ServerSocket(0,1,InetAddress.getLoopbackAddress());server.setSoTimeout(180000);
                String executable=Path.of(System.getProperty("java.home"),"bin",System.getProperty("os.name").startsWith("Windows")?"java.exe":"java").toString();
                String cp=String.join(File.pathSeparator,paths.stream().map(p->dir.resolve(p).toString()).toList());
                List<String> launch=new ArrayList<>(List.of(executable,"-Xms32m","-Xmx384m","--enable-native-access=ALL-UNNAMED"));
                if(System.getProperty("os.name").startsWith("Mac"))launch.addAll(List.of("--add-opens=java.desktop/sun.awt=ALL-UNNAMED","--add-opens=java.desktop/sun.lwawt=ALL-UNNAMED","--add-opens=java.desktop/sun.lwawt.macosx=ALL-UNNAMED"));
                launch.addAll(List.of("-Dphone.port="+server.getLocalPort(),"-Dphone.token="+token,"-cp",cp,"org.cef.browser.PhoneBrowserRuntime"));
                process=new ProcessBuilder(launch).directory(dir.toFile()).redirectErrorStream(true).redirectOutput(dir.resolve("latest.log").toFile()).start();
            }
            Socket accepted=server.accept();synchronized(this){if(closed){accepted.close();return;}socket=accepted;socket.setTcpNoDelay(true);socket.setSoTimeout(120000);}
            DataInputStream in=new DataInputStream(new BufferedInputStream(accepted.getInputStream(),262144));if(!token.equals(in.readUTF()))throw new IOException("Browser handshake failed");
            synchronized(this){controls=new DataOutputStream(new BufferedOutputStream(accepted.getOutputStream()));}
            Thread.ofVirtual().name("Phone browser input").start(this::writeControls);
            while(!closed){switch(in.readUnsignedByte()){
                case 1->{int w=in.readInt(),h=in.readInt();if(w<1||h<1||w>4096||h>4096)throw new IOException("Invalid frame size");byte[] frame=new byte[w*h*4];in.readFully(frame);if(attached&&w==viewWidth&&h==viewHeight){pending=new Frame(w,h,frame);frames++;status="";}}
                case 2->status=in.readUTF();
                case 3->url=in.readUTF();
                case 4->{}
                case 5->loading=in.readBoolean();
                case 6->{if(application.equals("browser")){home();homeChanged=true;}}
                default->throw new IOException("Invalid browser frame");
            }}
        }catch(Exception e){if(!closed){failed=true;status="Браузер не запущен. См. browser/latest.log";org.slf4j.LoggerFactory.getLogger("vaporworks").warn("Phone browser failed",e);}}finally{stop();}
    }
    @FunctionalInterface private interface Command{void write(DataOutputStream out)throws IOException;}
    private byte[] packet(int op,Command command){try{var bytes=new ByteArrayOutputStream();var out=new DataOutputStream(bytes);out.writeByte(op);command.write(out);return bytes.toByteArray();}catch(IOException e){return new byte[0];}}
    private void send(int op,Command command){if(!closed)commands.offer(packet(op,command));}
    private void writeControls(){try{while(!closed){byte[] event=commands.poll(8,java.util.concurrent.TimeUnit.MILLISECONDS);if(event!=null)controls.write(event);byte[] move=motion.getAndSet(null);if(move!=null)controls.write(move);controls.flush();}}catch(Exception e){if(!closed)status="Соединение с браузером потеряно";}}
    void navigate(String address){String value=address.strip();if(value.isEmpty())return;if(!value.matches("(?i)^https?://.*"))value=value.contains(" ")||!value.contains(".")?"https://www.google.com/search?q="+URLEncoder.encode(value,java.nio.charset.StandardCharsets.UTF_8):"https://"+value;if(value.length()>4000)return;String target=value;if(homePage()){send(12,o->{});send(8,o->o.writeBoolean(true));}home=false;url=target;loading=true;pageFrame=false;waitingSince=System.currentTimeMillis();pending=null;send(1,o->o.writeUTF(target));}
    void back(){if(!homePage())send(2,o->{});}void forward(){send(10,o->{});}void reload(){loading=true;pageFrame=false;pending=null;waitingSince=System.currentTimeMillis();send(3,o->{});}
    void mouse(int type,int x,int y,int button){Command data=o->{o.writeInt(type);o.writeInt(x);o.writeInt(y);o.writeInt(button);};if(type==503)motion.set(packet(4,data));else{motion.set(null);send(4,data);}}
    void scroll(int x,int y,int amount){send(5,o->{o.writeInt(x);o.writeInt(y);o.writeInt(amount);});}
    void key(int key,int modifiers,boolean down){if(key>0)send(6,o->{o.writeInt(key);o.writeInt(modifiers);o.writeBoolean(down);});}
    void text(String value){if(value!=null&&!value.isEmpty())send(7,o->o.writeUTF(value.substring(0,Math.min(8000,value.length()))));}
    String url(){return homePage()?"":url;}String status(){return status;}long frames(){return frames;}
    void draw(GuiGraphicsExtractor g,int x,int y,int w,int h){
        Frame pixels=pending;pending=null;if(pixels!=null&&!closed&&pixels.width==viewWidth&&pixels.height==viewHeight){
            pageFrame=true;
            boolean changed=texture==null||textureWidth!=pixels.width||textureHeight!=pixels.height;
            NativeImage image=changed?new NativeImage(pixels.width,pixels.height,false):texture.getPixels();
            // Protocol bytes are RGBA, matching NativeImage storage. One bulk copy
            // avoids a Java/native pixel write for every pixel on the render thread.
            org.lwjgl.system.MemoryUtil.memByteBuffer(image.getPointer(),pixels.pixels.length).put(pixels.pixels);if(changed){texture=new PhoneSmoothTexture("Chromium framebuffer",image);Minecraft.getInstance().getTextureManager().register(TEXTURE,texture);}else texture.upload();textureWidth=pixels.width;textureHeight=pixels.height;
        }
        boolean branded=Set.of("youtube","tiktok","neftgames").contains(application);
        // Streaming sites may keep loading after their first usable frame.
        // A loading event must never cover that frame with the application logo.
        boolean slow=!pageFrame&&System.currentTimeMillis()-waitingSince>=20000;
        boolean splash=branded&&!pageFrame&&!failed&&!slow;
        g.fill(x,y,x+w,y+h,branded?0xff000000:0xfff8f9fb);if(texture!=null&&pageFrame&&!splash&&textureWidth==viewWidth&&textureHeight==viewHeight)g.blit(RenderPipelines.GUI_TEXTURED,TEXTURE,x,y,0,0,w,h,textureWidth,textureHeight,textureWidth,textureHeight,-1);
        if(splash){PhoneIcons.draw(g,application+"_splash",x+w/2,y+h/2,64,-1);return;}
        if(loading&&!pageFrame&&status.isEmpty()){PhoneTypography.draw(g,Minecraft.getInstance().font,PhoneTheme.label("Загрузка…"),x+12,y+12,0xff172234);}
        if(slow&&!failed){g.fill(x,y,x+w,y+52,0xee172234);var font=Minecraft.getInstance().font;PhoneTypography.draw(g,font,PhoneTheme.label("Страница долго не отвечает"),x+6,y+8,0xffffffff);PhoneTypography.draw(g,font,PhoneTheme.label("Меню ⋯ → Обновить"),x+6,y+25,0xffc6d3e3);return;}
        if(!status.isEmpty()){g.fill(x,y,x+w,y+38,0xee172234);var font=Minecraft.getInstance().font;PhoneTypography.draw(g,font,PhoneTheme.label(font.plainSubstrByWidth(status,w-12)),x+6,y+8,0xffffffff);if(frames==0)PhoneTypography.draw(g,font,PhoneTheme.label("Первый запуск: загрузка Chromium"),x+6,y+23,0xffc6d3e3);}
    }
    private synchronized void stop(){try{if(socket!=null)socket.close();if(server!=null)server.close();}catch(IOException ignored){}controls=null;if(process!=null){Process p=process;process=null;p.destroy();Thread.ofVirtual().start(()->{try{if(!p.waitFor(3,java.util.concurrent.TimeUnit.SECONDS))p.destroyForcibly();}catch(InterruptedException e){Thread.currentThread().interrupt();}});}}
    public void close(){closed=true;stop();pending=null;if(texture!=null){Minecraft.getInstance().getTextureManager().release(TEXTURE);texture=null;}}
}
