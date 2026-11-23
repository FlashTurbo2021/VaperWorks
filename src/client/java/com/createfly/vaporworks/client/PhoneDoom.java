package com.createfly.vaporworks.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;

/** Runs the GPL Doom engine as a separate, offscreen Java process. */
final class PhoneDoom implements AutoCloseable {
    private static final Identifier TEXTURE=Identifier.fromNamespaceAndPath("vaporworks","phone_doom");
    private final Set<Integer> held=new HashSet<>();
    private volatile boolean closed;
    private volatile String status="Запуск DOOM…";
    private volatile int[] pending;
    private volatile long frames;
    private int sensitivity=100;
    void sensitivity(int percent){sensitivity=Math.clamp(percent,25,400);}
    private Process process;
    private ServerSocket server;
    private Socket socket;
    private DataOutputStream controls;
    private PhoneSmoothTexture texture;
    PhoneDoom(){Thread worker=new Thread(this::run,"Phone Doom bridge");worker.setDaemon(true);worker.start();}
    private void run(){
        try {
            Path dir=Minecraft.getInstance().gameDirectory.toPath().resolve("vaporworks/doom");Files.createDirectories(dir);
            for(String name:List.of("runtime.jar","freedoom1.wad","default.cfg","mochadoom.cfg")){
                Path dest=dir.resolve(name);if(name.endsWith(".cfg")&&Files.exists(dest))continue;
                try(InputStream in=PhoneDoom.class.getResourceAsStream("/doom/"+name)){
                    if(in==null)throw new IOException("Missing Doom resource: "+name);
                    byte[] contents=in.readAllBytes();if(!Files.exists(dest)||!Arrays.equals(Files.readAllBytes(dest),contents))Files.write(dest,contents);
                }
            }
            try(InputStream personal=PhoneDoom.class.getResourceAsStream("/doom/DOOM.WAD")){
                if(personal!=null){byte[] wad=personal.readAllBytes();if(wad.length<12||!Arrays.equals(Arrays.copyOf(wad,4),new byte[]{'I','W','A','D'}))throw new IOException("Invalid bundled personal IWAD");Path dest=dir.resolve("DOOM.WAD");if(!Files.exists(dest))Files.write(dest,wad);}
            }
            String iwad=selectIwad(dir);
            String token=UUID.randomUUID().toString();
            synchronized(this){
                if(closed)return;
                server=new ServerSocket(0,1,InetAddress.getLoopbackAddress());server.setSoTimeout(20000);
                String engineClasspath=dir.resolve("runtime.jar")+File.pathSeparator+Path.of(org.lwjgl.openal.AL.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toString()+File.pathSeparator+Path.of(org.lwjgl.system.MemoryUtil.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
                String executable=Path.of(System.getProperty("java.home"),"bin",System.getProperty("os.name").startsWith("Windows")?"java.exe":"java").toString();
                process=new ProcessBuilder(executable,"-Xms32m","-Xmx192m","-Djava.awt.headless=true","--enable-native-access=ALL-UNNAMED","--add-exports=java.desktop/com.sun.media.sound=ALL-UNNAMED","-Djava.library.path="+System.getProperty("java.library.path"),"-Dorg.lwjgl.librarypath="+System.getProperty("org.lwjgl.librarypath",System.getProperty("java.library.path")),"-Dphone.port="+server.getLocalPort(),"-Dphone.token="+token,"-cp",engineClasspath,"mochadoom.Engine","-iwad",iwad,"-config","default.cfg","mochadoom.cfg","-indexed","-multiply","1")
                    .directory(dir.toFile()).redirectErrorStream(true).redirectOutput(dir.resolve("latest.log").toFile()).start();
            }
            Socket accepted=server.accept();
            synchronized(this){if(closed){accepted.close();return;}socket=accepted;socket.setTcpNoDelay(true);socket.setSoTimeout(15000);}
            DataInputStream input=new DataInputStream(new BufferedInputStream(accepted.getInputStream(),262144));
            if(!token.equals(input.readUTF()))throw new IOException("Doom handshake failed");
            synchronized(this){controls=new DataOutputStream(accepted.getOutputStream());}
            while(!closed){
                int w=input.readInt(),h=input.readInt();if(w!=320||h!=200)throw new IOException("Unexpected Doom frame size");
                int[] frame=new int[w*h];for(int i=0;i<frame.length;i++)frame[i]=input.readInt()|0xff000000;
                pending=frame;frames++;status="";
            }
        }catch(Exception e){if(!closed){status="Не удалось запустить DOOM";org.slf4j.LoggerFactory.getLogger("vaporworks").warn("Phone Doom failed; see vaporworks/doom/latest.log",e);}}
        finally{stopProcess();}
    }
    /** Personal game data stays outside the distributable mod. */
    static String selectIwad(Path dir) throws IOException {
        for(String name:List.of("DOOM.WAD","doom.wad")){
            Path file=dir.resolve(name);
            if(!Files.isRegularFile(file))continue;
            try(InputStream in=Files.newInputStream(file)){
                if(!Arrays.equals(in.readNBytes(4),new byte[]{'I','W','A','D'}))throw new IOException("Invalid IWAD: "+file);
            }
            return name;
        }
        return "freedoom1.wad";
    }
    synchronized void key(int scan,boolean down){
        if(closed||controls==null||scan<0)return;
        if(down?!held.add(scan):!held.remove(scan))return;
        try{controls.writeByte(scan);controls.writeBoolean(down);controls.flush();}catch(IOException e){status="DOOM завершён";}
    }
    synchronized void mouse(double dx){
        if(closed||controls==null)return;
        int movement=(int)Math.clamp(Math.round(dx*8*sensitivity/100.0),-2048,2048);if(movement==0)return;
        try{controls.writeByte(255);controls.writeInt(movement);controls.flush();}catch(IOException e){status="DOOM завершён";}
    }
    void tap(int scan){key(scan,true);key(scan,false);}
    synchronized void releaseKeys(){for(int scan:List.copyOf(held))key(scan,false);}
    static int scan(int key){
        // PC/AT scan codes expected by the original Doom input layer.
        if(key>=InputConstants.KEY_1&&key<=InputConstants.KEY_9)return 2+key-InputConstants.KEY_1;
        return switch(key){
            case InputConstants.KEY_0->11;
            case InputConstants.KEY_W->17;case InputConstants.KEY_S->31;
            case InputConstants.KEY_A->30;case InputConstants.KEY_D->32;
            case InputConstants.KEY_E->18;case InputConstants.KEY_SPACE->29;
            case InputConstants.KEY_LEFT->105;case InputConstants.KEY_RIGHT->106;
            case InputConstants.KEY_UP->103;case InputConstants.KEY_DOWN->108;
            case InputConstants.KEY_RETURN,InputConstants.KEY_NUMPADENTER->28;
            case InputConstants.KEY_BACKSPACE->14;case InputConstants.KEY_ESCAPE->1;
            case InputConstants.KEY_Q->16;case InputConstants.KEY_R->19;case InputConstants.KEY_T->20;
            case InputConstants.KEY_Y->21;case InputConstants.KEY_U->22;case InputConstants.KEY_I->23;case InputConstants.KEY_O->24;case InputConstants.KEY_P->25;
            case InputConstants.KEY_F->33;case InputConstants.KEY_G->34;case InputConstants.KEY_H->35;case InputConstants.KEY_J->36;case InputConstants.KEY_K->37;case InputConstants.KEY_L->38;
            case InputConstants.KEY_Z->44;case InputConstants.KEY_X->45;case InputConstants.KEY_C->46;case InputConstants.KEY_V->47;case InputConstants.KEY_B->48;case InputConstants.KEY_N->49;case InputConstants.KEY_M->50;
            case InputConstants.KEY_TAB->15;
            case InputConstants.KEY_F2->60;case InputConstants.KEY_F3->61;
            default->-1;
        };
    }
    void draw(GuiGraphicsExtractor g,int x,int y,int width){
        int[] frame=pending;pending=null;
        if(frame!=null){
            NativeImage image=new NativeImage(320,200,false);
            for(int yy=0;yy<200;yy++)for(int xx=0;xx<320;xx++)image.setPixel(xx,yy,frame[yy*320+xx]);
            if(texture==null){texture=new PhoneSmoothTexture("Doom framebuffer",image);Minecraft.getInstance().getTextureManager().register(TEXTURE,texture);}
            else{texture.setPixels(image);texture.upload();}
        }
        g.fill(x,y,x+width,y+width*3/4,0xff000000);
        if(texture!=null)g.blit(RenderPipelines.GUI_TEXTURED,TEXTURE,x,y,0,0,width,width*3/4,320,200,320,200,-1);
        if(!status.isEmpty())PhoneTypography.draw(g,Minecraft.getInstance().font,PhoneTheme.label(status),x+6,y+width*3/8-6,0xffeeeeee);
    }
    String status(){return status;}
    long frames(){return frames;}
    private synchronized void stopProcess(){
        try{if(socket!=null)socket.close();}catch(IOException ignored){}
        try{if(server!=null)server.close();}catch(IOException ignored){}
        controls=null;
        if(process!=null){process.destroy();Process ending=process;Thread.ofVirtual().start(()->{try{if(!ending.waitFor(2,java.util.concurrent.TimeUnit.SECONDS))ending.destroyForcibly();}catch(InterruptedException ignored){Thread.currentThread().interrupt();}});process=null;}
    }
    @Override public void close(){closed=true;stopProcess();held.clear();pending=null;if(texture!=null){Minecraft.getInstance().getTextureManager().release(TEXTURE);texture=null;}}
}
