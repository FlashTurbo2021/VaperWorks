/* SPDX-License-Identifier: GPL-3.0-or-later
 * Vaporworks offscreen transport for Vanilla Mocha Doom, 2026.
 * Independent process: length-prefixed ARGB frames out, key transitions in.
 */
package mochadoom;
import doom.DoomMain;
import doom.event_t;
import doom.evtype_t;
import g.Signals.ScanCode;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.*;
import java.util.concurrent.ConcurrentLinkedQueue;
public final class PhoneBridge {
    private static DataOutputStream out;
    private static final ConcurrentLinkedQueue<event_t> keys=new ConcurrentLinkedQueue<>();
    private static long lastFrame;
    private static volatile int volume=-1;
    public static void connect(DoomMain<?,?> doom) throws IOException {
        Socket socket=new Socket(InetAddress.getLoopbackAddress(),Integer.parseInt(System.getProperty("phone.port")));
        socket.setTcpNoDelay(true);
        out=new DataOutputStream(new BufferedOutputStream(socket.getOutputStream(),262144));
        out.writeUTF(System.getProperty("phone.token"));out.flush();
        Thread input=new Thread(()->{
            try {
                DataInputStream in=new DataInputStream(socket.getInputStream());
                while(true){int code=in.readUnsignedByte();if(code==254){volume=Math.max(0,Math.min(100,in.readInt()));continue;}if(code==255){int dx=in.readInt();keys.add(new event_t.mouseevent_t(evtype_t.ev_mouse,0,dx,0));continue;}boolean down=in.readBoolean();if(code<ScanCode.values().length)keys.add(new event_t.keyevent_t(down?evtype_t.ev_keydown:evtype_t.ev_keyup,ScanCode.values()[code]));}
            }catch(IOException e){System.exit(0);}
        },"Phone Doom input");input.setDaemon(true);input.start();
    }
    public static void frame(DoomMain<?,?> doom) {
        int requested=volume;if(requested>=0){volume=-1;int level=(requested*127+50)/100;doom.doomSound.SetSfxVolume(level);doom.doomSound.SetMusicVolume(level);}
        for(event_t key;(key=keys.poll())!=null;)doom.PostEvent(key);
        long now=System.nanoTime();if(now-lastFrame<28_000_000L)return;lastFrame=now;
        try {
            BufferedImage image=(BufferedImage)doom.graphicSystem.getScreenImage();
            int w=image.getWidth(),h=image.getHeight();int[] pixels=image.getRGB(0,0,w,h,null,0,w);
            out.writeInt(w);out.writeInt(h);for(int pixel:pixels)out.writeInt(pixel);out.flush();
        }catch(IOException e){System.exit(0);}
    }
}
