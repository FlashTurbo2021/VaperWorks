package org.cef.browser;

import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.*;
import java.nio.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import me.friwi.jcefmaven.CefAppBuilder;
import org.cef.*;
import org.cef.callback.CefDragData;
import org.cef.handler.*;

/** CPU offscreen Chromium. No JOGL canvas and no Minecraft graphics calls. */
public final class PhoneBrowserRuntime extends CefBrowser_N implements CefRenderHandler {
    private volatile int WIDTH=612, HEIGHT=900;
    private record Frame(int width,int height,int[] pixels){}
    private final Canvas source=new Canvas();
    private volatile Frame frame;
    private volatile int[] view;
    private Rectangle popupRect=new Rectangle();
        private static DataOutputStream output;
    private int pressed;
    private boolean focused;
    private volatile double zoom=2.2239;
    @Override public synchronized void setFocus(boolean value){if(focused==value)return;focused=value;super.setFocus(value);}
    private volatile boolean visible=true;
    private volatile String allowedHost="";
    private String application="";
    private final java.util.List<String> visits=new java.util.ArrayList<>();private int visitIndex=-1;private String historyTarget="";
    private synchronized void visited(String url){if(url.equals("about:blank")||!allowed(url))return;if(url.equals(historyTarget)){historyTarget="";return;}if(visitIndex>=0&&visits.get(visitIndex).equals(url))return;while(visits.size()>visitIndex+1)visits.remove(visits.size()-1);visits.add(url);visitIndex=visits.size()-1;}
    private synchronized void resetVisits(){visits.clear();visitIndex=-1;historyTarget="";}
    private synchronized void history(int delta){int next=visitIndex+delta;if(next>=0&&next<visits.size()){visitIndex=next;historyTarget=visits.get(next);loadURL(historyTarget);}else if(delta<0&&application.equals("browser"))boundary();}
    static synchronized void boundary(){try{output.writeByte(6);output.flush();}catch(IOException ignored){}}

    private boolean allowed(String value){if(value.equals("about:blank"))return false;if(allowedHost.isEmpty())return true;try{String host=URI.create(value).getHost();return host!=null&&(host.equals(allowedHost)||host.endsWith("."+allowedHost));}catch(Exception e){return false;}}
    PhoneBrowserRuntime(CefClient client,String url){super(client,url,null,null,null,null);source.setSize(WIDTH,HEIGHT);}
    public void createImmediately(){createBrowser(getClient(),0,getUrl(),true,false,null,getRequestContext());}
    public Component getUIComponent(){return source;}
    public CefRenderHandler getRenderHandler(){return this;}
    protected CefBrowser_N createDevToolsBrowser(CefClient c,String u,CefRequestContext r,CefBrowser_N p,Point at){return null;}
    public Rectangle getViewRect(CefBrowser b){return new Rectangle(0,0,WIDTH,HEIGHT);}
    public boolean getScreenInfo(CefBrowser b,CefScreenInfo info){info.Set(1,32,8,false,getViewRect(b),getViewRect(b));return true;}
    public Point getScreenPoint(CefBrowser b,Point p){return p;}
    public void onPopupShow(CefBrowser b,boolean show){if(!show&&view!=null)frame=new Frame(WIDTH,HEIGHT,view.clone());}
    public void onPopupSize(CefBrowser b,Rectangle size){popupRect=new Rectangle(size);}
    public synchronized void onPaint(CefBrowser b,boolean popup,Rectangle[] dirty,ByteBuffer pixels,int w,int h){
        if(popup){if(view==null)return;int[] next=view.clone();IntBuffer data=pixels.order(ByteOrder.LITTLE_ENDIAN).asIntBuffer();Rectangle r=popupRect;for(int y=0;y<h;y++)for(int x=0;x<w;x++){int xx=r.x+x,yy=r.y+y;if(xx>=0&&xx<WIDTH&&yy>=0&&yy<HEIGHT)next[yy*WIDTH+xx]=data.get(y*w+x);}frame=new Frame(WIDTH,HEIGHT,next);return;}
        if(w!=WIDTH||h!=HEIGHT)return;
        int[] next=new int[w*h];pixels.order(ByteOrder.LITTLE_ENDIAN).asIntBuffer().get(next);view=next;frame=new Frame(WIDTH,HEIGHT,next);
    }
    public void addOnPaintListener(Consumer<CefPaintEvent> l){}
    public void setOnPaintListener(Consumer<CefPaintEvent> l){}
    public void removeOnPaintListener(Consumer<CefPaintEvent> l){}
    public boolean onCursorChange(CefBrowser b,int cursor){return true;}
    public boolean startDragging(CefBrowser b,CefDragData data,int mask,int x,int y){return false;}
    public void updateDragCursor(CefBrowser b,int op){}
    public CompletableFuture<BufferedImage> createScreenshot(boolean nativeResolution){return CompletableFuture.failedFuture(new UnsupportedOperationException());}
    static synchronized void status(String value){try{output.writeByte(2);output.writeUTF(value);output.flush();}catch(IOException ignored){}}
    static synchronized void loading(boolean value){try{output.writeByte(5);output.writeBoolean(value);output.flush();}catch(IOException ignored){}}
    static synchronized void heartbeat()throws IOException{output.writeByte(4);output.flush();}
    static synchronized void image(Frame f)throws IOException{int[] pixels=f.pixels;byte[] bytes=new byte[pixels.length*4];for(int i=0,j=0;i<pixels.length;i++){int p=pixels[i];bytes[j++]=(byte)(p>>>16);bytes[j++]=(byte)(p>>>8);bytes[j++]=(byte)p;bytes[j++]=(byte)255;}output.writeByte(1);output.writeInt(f.width);output.writeInt(f.height);output.write(bytes);output.flush();}
    static synchronized void address(String value){try{output.writeByte(3);output.writeUTF(value.length()>4000?value.substring(0,4000):value);output.flush();}catch(IOException ignored){}}
    public static void main(String[] args)throws Exception{
        if(!"cef".equals(System.getenv("VAPORWORKS_BROWSER"))){PhoneChromeRuntime.run();return;}
        try(Socket socket=new Socket(InetAddress.getLoopbackAddress(),Integer.parseInt(System.getProperty("phone.port")))){
            socket.setTcpNoDelay(true);output=new DataOutputStream(new BufferedOutputStream(socket.getOutputStream(),262144));output.writeUTF(System.getProperty("phone.token"));output.flush();
            status("Подготовка Chromium…");
            CefAppBuilder builder=new CefAppBuilder();builder.setInstallDir(new File("chromium-146"));
            builder.setProgressHandler((state,percent)->status("Chromium: "+state+(percent>=0?" "+(int)percent+"%":"")));
            builder.getCefSettings().windowless_rendering_enabled=true;
            builder.getCefSettings().user_agent="Mozilla/5.0 (Linux; Android 16; Pixel 10) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/146.0.0.0 Mobile Safari/537.36";
            builder.getCefSettings().cache_path=new File("profile").getAbsolutePath();
            builder.addJcefArgs("--disable-gpu","--disable-gpu-compositing","--autoplay-policy=user-gesture-required");
            builder.setAppHandler(new me.friwi.jcefmaven.MavenCefAppHandlerAdapter(){});
            CefApp app=builder.build();CefClient client=app.createClient();
            PhoneBrowserRuntime browser=new PhoneBrowserRuntime(client,"https://www.google.com");
            // Minecraft owns keyboard focus; the offscreen Canvas has no native AWT window.
            client.addFocusHandler(new CefFocusHandlerAdapter(){public boolean onSetFocus(CefBrowser b,CefFocusHandler.FocusSource source){return false;}});
            client.addRequestHandler(new CefRequestHandlerAdapter(){public boolean onBeforeBrowse(CefBrowser b,CefFrame f,org.cef.network.CefRequest request,boolean gesture,boolean redirect){return f.isMain()&&!browser.allowed(request.getURL());}});
            client.addDisplayHandler(new CefDisplayHandlerAdapter(){public void onAddressChange(CefBrowser b,CefFrame f,String url){if(f.isMain()){browser.visited(url);address(url);}}});
            client.addLoadHandler(new CefLoadHandlerAdapter(){public void onLoadingStateChange(CefBrowser b,boolean busy,boolean back,boolean forward){loading(busy);}public void onLoadEnd(CefBrowser b,CefFrame f,int code){if(f.isMain())b.setZoomLevel(browser.zoom);}});
            client.addContextMenuHandler(new CefContextMenuHandlerAdapter(){public void onBeforeContextMenu(CefBrowser b,CefFrame f,org.cef.callback.CefContextMenuParams params,org.cef.callback.CefMenuModel menu){menu.clear();}});
            client.addLifeSpanHandler(new CefLifeSpanHandlerAdapter(){public boolean onBeforePopup(CefBrowser b,CefFrame f,String target,String name){if(target.matches("(?i)^https?://.*")&&browser.allowed(target))b.loadURL(target);return true;}public void onAfterCreated(CefBrowser b){browser.wasResized(browser.WIDTH,browser.HEIGHT);browser.setZoomLevel(browser.zoom);browser.setFocus(true);}});
            browser.createImmediately();
            Thread writer=new Thread(()->{try{while(!socket.isClosed()){heartbeat();if(browser.visible){Frame f=browser.frame;browser.frame=null;if(f!=null)image(f);}Thread.sleep(browser.visible?33:500);}}catch(Exception e){System.exit(0);}},"Frames");writer.setDaemon(true);writer.start();
            DataInputStream in=new DataInputStream(new BufferedInputStream(socket.getInputStream()));
            try{while(true){int command=in.readUnsignedByte();switch(command){
                case 1 -> {String target=in.readUTF();if(browser.allowed(target))browser.loadURL(target);}
                case 2 -> browser.history(-1);
                case 3 -> browser.reload();
                case 4 -> {int type=in.readInt(),x=in.readInt(),y=in.readInt(),button=in.readInt();int awt=button==0?1:button==1?3:2;int mask=awt==1?InputEvent.BUTTON1_DOWN_MASK:awt==3?InputEvent.BUTTON3_DOWN_MASK:InputEvent.BUTTON2_DOWN_MASK;if(type==MouseEvent.MOUSE_PRESSED)browser.pressed=mask;if(type==MouseEvent.MOUSE_RELEASED)browser.pressed=0;if(type==MouseEvent.MOUSE_PRESSED)browser.setFocus(true);browser.sendMouseEvent(new MouseEvent(browser.source,type,System.currentTimeMillis(),browser.pressed,x,y,1,false,type==MouseEvent.MOUSE_MOVED||type==MouseEvent.MOUSE_DRAGGED?0:awt));}
                case 5 -> {int x=in.readInt(),y=in.readInt(),rotation=in.readInt();browser.sendMouseWheelEvent(new MouseWheelEvent(browser.source,MouseEvent.MOUSE_WHEEL,System.currentTimeMillis(),0,x,y,0,false,MouseWheelEvent.WHEEL_UNIT_SCROLL,3,(int)Math.copySign(Math.max(1,Math.abs(rotation)/40),rotation)));}
                case 6 -> {int code=in.readInt(),mods=in.readInt();boolean down=in.readBoolean();browser.sendKeyEvent(new KeyEvent(browser.source,down?KeyEvent.KEY_PRESSED:KeyEvent.KEY_RELEASED,System.currentTimeMillis(),mods,code,code==10?'\n':code==9?'\t':code==8?'\b':KeyEvent.CHAR_UNDEFINED));if(down&&code==10)browser.sendKeyEvent(new KeyEvent(browser.source,KeyEvent.KEY_TYPED,System.currentTimeMillis(),mods,0,'\r'));}
                case 7 -> {String chars=in.readUTF();for(char ch:chars.toCharArray())browser.sendKeyEvent(new KeyEvent(browser.source,KeyEvent.KEY_TYPED,System.currentTimeMillis(),0,KeyEvent.VK_UNDEFINED,ch));}
                case 8 -> {browser.visible=in.readBoolean();browser.setWindowVisibility(browser.visible);browser.setFocus(browser.visible);browser.setWindowlessFrameRate(browser.visible?30:1);if(!browser.visible){browser.pressed=0;browser.executeJavaScript("document.querySelectorAll('video,audio').forEach(e=>e.pause())",browser.getURL(),0);}else if(browser.view!=null)browser.frame=new Frame(browser.WIDTH,browser.HEIGHT,browser.view);}
                case 9 -> {browser.allowedHost=in.readUTF();String appName=in.readUTF();if(!browser.application.equals(appName)){browser.application=appName;browser.resetVisits();}}
                case 12 -> browser.resetVisits();
                case 10 -> browser.history(1);
                case 11 -> {int w=in.readInt(),h=in.readInt();double zoom=in.readDouble();if(w<1||h<1||w>4096||h>4096||!Double.isFinite(zoom))throw new IOException("Invalid viewport");synchronized(browser){browser.WIDTH=w;browser.HEIGHT=h;browser.zoom=zoom;browser.setZoomLevel(zoom);browser.frame=null;browser.view=null;browser.source.setSize(w,h);browser.wasResized(w,h);}}
                default -> throw new IOException("Unknown command");
            }}}finally{browser.close(true);client.dispose();app.dispose();}
        }catch(Throwable t){t.printStackTrace();status("Ошибка запуска Chromium. См. browser/latest.log");System.exit(1);}
    }
}
