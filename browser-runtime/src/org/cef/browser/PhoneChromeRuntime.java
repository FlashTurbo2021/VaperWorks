package org.cef.browser;

import com.google.gson.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import javax.imageio.ImageIO;

/** Isolated installed Chrome backend, preserving native media codecs and audio. */
final class PhoneChromeRuntime implements AutoCloseable, WebSocket.Listener {
    private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final AtomicInteger ids=new AtomicInteger();
    private CompletableFuture<?> writes=CompletableFuture.completedFuture(null);
    private final Map<Integer,CompletableFuture<JsonObject>> replies=new ConcurrentHashMap<>();
    private final AtomicReference<String> frame=new AtomicReference<>();
    private final Queue<byte[]> events=new ConcurrentLinkedQueue<>();
    private final StringBuilder incoming=new StringBuilder();
    private WebSocket ws;private Process chrome;private DataOutputStream out;
    private volatile boolean visible=true,closed;private String targetId="";private volatile String host="",mainFrame="";
    private volatile String application="";private volatile int historyFloor=1,historyGeneration;private volatile boolean awaitingRoot,resolvingRoot;
    private int width=612,height=900,buttons;private double scale=1;
    static Path executable(){
        if(Boolean.getBoolean("vaporworks.chrome.managed"))return null;
        String override=System.getProperty("vaporworks.chrome","");
        if(!override.isBlank()&&Files.isExecutable(Path.of(override)))return Path.of(override);
        List<String> paths=new ArrayList<>(List.of("/opt/google/chrome/chrome","/usr/bin/google-chrome-stable","/usr/bin/google-chrome","/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"));
        for(String env:List.of("PROGRAMFILES","PROGRAMFILES(X86)","LOCALAPPDATA")){String base=System.getenv(env);if(base!=null)paths.add(base+"/Google/Chrome/Application/chrome.exe");}
        paths.add(System.getProperty("user.home")+"/Applications/Google Chrome.app/Contents/MacOS/Google Chrome");
        for(String p:paths)if(Files.isExecutable(Path.of(p)))return Path.of(p);return null;
    }
    private boolean allowed(String url){if(host.isEmpty()||url.equals("about:blank"))return true;try{String h=URI.create(url).getHost();return h!=null&&(h.equals(host)||h.endsWith("."+host));}catch(Exception e){return false;}}
    private synchronized CompletableFuture<JsonObject> command(String name,JsonObject params){
        int id=ids.incrementAndGet();JsonObject msg=new JsonObject();msg.addProperty("id",id);msg.addProperty("method",name);msg.add("params",params);
        CompletableFuture<JsonObject> result=new CompletableFuture<>();replies.put(id,result);
        writes=writes.handle((r,e)->null).thenCompose(ignored->ws.sendText(msg.toString(),true)).whenComplete((r,e)->{if(e!=null){replies.remove(id);result.completeExceptionally(e);}});return result.orTimeout(15,TimeUnit.SECONDS).whenComplete((r,e)->replies.remove(id));
    }
    private static JsonObject obj(Object... pairs){JsonObject o=new JsonObject();for(int i=0;i<pairs.length;i+=2){String k=(String)pairs[i];Object v=pairs[i+1];if(v instanceof Boolean b)o.addProperty(k,b);else if(v instanceof Number n)o.addProperty(k,n);else o.addProperty(k,String.valueOf(v));}return o;}
    private void eval(String js){command("Runtime.evaluate",obj("expression",js));}
    private void text(int kind,String value){try{var bytes=new ByteArrayOutputStream();var packet=new DataOutputStream(bytes);packet.writeByte(kind);packet.writeUTF(value.substring(0,Math.min(4000,value.length())));events.offer(bytes.toByteArray());}catch(IOException ignored){}}
    private void busy(boolean value){events.offer(new byte[]{5,(byte)(value?1:0)});}
    private void flushEvents()throws IOException{byte[] event;while((event=events.poll())!=null)out.write(event);out.flush();}
    private void navigate(String url){if(allowed(url))command("Page.navigate",obj("url",url));}
    @Override public void onOpen(WebSocket socket){socket.request(1);}
    @Override public CompletionStage<?> onText(WebSocket socket,CharSequence data,boolean last){
        incoming.append(data);if(last){try{receive(JsonParser.parseString(incoming.toString()).getAsJsonObject());}catch(Exception e){System.err.println("Chrome event: "+e.getClass().getSimpleName());}incoming.setLength(0);}socket.request(1);return null;
    }
    private void receive(JsonObject message){
        if(message.has("id")){var f=replies.remove(message.get("id").getAsInt());if(f!=null){if(message.has("error"))f.completeExceptionally(new IOException(message.get("error").toString()));else f.complete(message.has("result")?message.getAsJsonObject("result"):new JsonObject());}return;}
        String method=message.get("method").getAsString();JsonObject p=message.has("params")?message.getAsJsonObject("params"):new JsonObject();
        switch(method){
            case "Page.screencastFrame" -> {if(visible)frame.set(p.get("data").getAsString());command("Page.screencastFrameAck",obj("sessionId",p.get("sessionId").getAsInt()));}
            case "Page.frameNavigated" -> {JsonObject f=p.getAsJsonObject("frame");if(!f.has("parentId")){mainFrame=f.get("id").getAsString();text(3,f.get("url").getAsString());rootCommitted(f.get("url").getAsString());}}
            case "Page.navigatedWithinDocument" -> {if(p.get("frameId").getAsString().equals(mainFrame))text(3,p.get("url").getAsString());}
            case "Page.frameStartedLoading" -> {if(p.get("frameId").getAsString().equals(mainFrame))busy(true);}
            case "Page.frameStoppedLoading" -> {if(p.get("frameId").getAsString().equals(mainFrame))busy(false);}
            case "Page.domContentEventFired" -> busy(false);
            case "Page.javascriptDialogOpening" -> command("Page.handleJavaScriptDialog",obj("accept",false));
            case "Fetch.requestPaused" -> {String id=p.get("requestId").getAsString(),url=p.getAsJsonObject("request").get("url").getAsString();boolean block=p.get("frameId").getAsString().equals(mainFrame)&&!allowed(url);command(block?"Fetch.failRequest":"Fetch.continueRequest",block?obj("requestId",id,"errorReason","BlockedByClient"):obj("requestId",id));}
            case "Page.windowOpen" -> navigate(p.get("url").getAsString());
            case "Target.targetCreated" -> {JsonObject t=p.getAsJsonObject("targetInfo");if(t.get("type").getAsString().equals("page")&&!t.get("targetId").getAsString().equals(targetId)){String url=t.get("url").getAsString();if(!url.equals("about:blank"))navigate(url);command("Target.closeTarget",obj("targetId",t.get("targetId").getAsString()));}}
        }
    }
    @Override public void onError(WebSocket socket,Throwable error){closed=true;}
    private void start(Path binary)throws Exception{
        Path profile=Path.of("chrome-profile").toAbsolutePath();Files.createDirectories(profile);Files.deleteIfExists(profile.resolve("DevToolsActivePort"));
        chrome=new ProcessBuilder(binary.toString(),"--headless=new","--force-device-scale-factor=4","--remote-debugging-address=127.0.0.1","--remote-debugging-port=0","--user-data-dir="+profile,"--no-first-run","--no-default-browser-check","--disable-extensions","--disable-background-networking","--enable-smooth-scrolling","--autoplay-policy=user-gesture-required","--window-size=612,900","about:blank").redirectErrorStream(true).redirectOutput(new File("chrome.log")).start();
        long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(20);Path active=profile.resolve("DevToolsActivePort");
        while(!Files.exists(active)){if(!chrome.isAlive()||System.nanoTime()>end)throw new IOException("Chrome did not start; see chrome.log");Thread.sleep(50);}
        String port=Files.readAllLines(active).get(0);JsonArray targets=null;
        while(System.nanoTime()<end){String body=http.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+"/json/list")).build(),HttpResponse.BodyHandlers.ofString()).body();targets=JsonParser.parseString(body).getAsJsonArray();if(!targets.isEmpty())break;Thread.sleep(50);}
        JsonObject target=null;for(JsonElement e:targets)if(e.getAsJsonObject().get("type").getAsString().equals("page")){target=e.getAsJsonObject();break;}
        if(target==null)throw new IOException("Chrome page unavailable");
        targetId=target.get("id").getAsString();
        ws=http.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(10)).buildAsync(URI.create(target.get("webSocketDebuggerUrl").getAsString()),this).get(10,TimeUnit.SECONDS);
        command("Page.enable",obj()).get();command("Runtime.enable",obj()).get();
        mainFrame=command("Page.getFrameTree",obj()).get().getAsJsonObject("frameTree").getAsJsonObject("frame").get("id").getAsString();
        command("Target.setDiscoverTargets",obj("discover",true)).get();
        command("Browser.setDownloadBehavior",obj("behavior","deny")).get();
        command("Emulation.setUserAgentOverride",obj("userAgent","Mozilla/5.0 (Linux; Android 16; Pixel 10) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/154.0.0.0 Mobile Safari/537.36")).get();
        JsonObject fetch=new JsonObject();JsonArray patterns=new JsonArray();patterns.add(obj("urlPattern","*","resourceType","Document","requestStage","Request"));fetch.add("patterns",patterns);command("Fetch.enable",fetch).get();
        resize();cast();System.out.println("PHONE_BROWSER_BACKEND=Chrome");navigate("https://www.google.com");
    }
    private void cast(){
        // Native DSF covers the largest phone scale (4), while these limits keep
        // the stream at the requested framebuffer size instead of CSS resolution.
        frame.set(null);
        command("Page.startScreencast",obj("format","jpeg","quality",95,"maxWidth",width,"maxHeight",height,"everyNthFrame",1));
    }
    private void resize(){int cssW=Math.max(1,(int)Math.round(width/scale)),cssH=Math.max(1,(int)Math.round(height/scale));command("Emulation.setDeviceMetricsOverride",obj("width",cssW,"height",cssH,"deviceScaleFactor",scale,"mobile",false));}
    private void history(int delta){int generation=historyGeneration;if(awaitingRoot)return;command("Page.getNavigationHistory",obj()).thenAccept(h->{if(generation!=historyGeneration)return;int index=h.get("currentIndex").getAsInt()+delta;var list=h.getAsJsonArray("entries");if(index>=historyFloor&&index<list.size()){var e=list.get(index).getAsJsonObject();String url=e.get("url").getAsString();if(!url.equals("about:blank")&&allowed(url))command("Page.navigateToHistoryEntry",obj("entryId",e.get("id").getAsInt()));}else if(delta<0&&application.equals("browser"))boundary();});}
    private void boundary(){events.offer(new byte[]{6});}
    private void resetHistory(){historyGeneration++;awaitingRoot=false;resolvingRoot=false;command("Page.stopLoading",obj()).join();awaitingRoot=true;command("Page.resetNavigationHistory",obj()).join();historyFloor=1;}
    private void rootCommitted(String url){if(!awaitingRoot||resolvingRoot||url.equals("about:blank"))return;resolvingRoot=true;int generation=historyGeneration;command("Page.getNavigationHistory",obj()).thenAccept(h->{if(generation!=historyGeneration)return;var entries=h.getAsJsonArray("entries");int current=h.get("currentIndex").getAsInt();historyFloor=current;for(int i=current;i>=0;i--)if(entries.get(i).getAsJsonObject().get("url").getAsString().equals(url)){historyFloor=i;break;}awaitingRoot=false;resolvingRoot=false;});}


    private void control(DataInputStream in)throws Exception{switch(in.readUnsignedByte()){
        case 1 -> navigate(in.readUTF());case 2 -> history(-1);case 3 -> command("Page.reload",obj());
        case 4 -> {int type=in.readInt(),x=in.readInt(),y=in.readInt(),button=in.readInt();String b=button==0?"left":button==1?"right":"middle";int mask=button==0?1:button==1?2:4;if(type==501)buttons|=mask;if(type==502)buttons&=~mask;command("Input.dispatchMouseEvent",obj("type",type==501?"mousePressed":type==502?"mouseReleased":"mouseMoved","x",x/scale,"y",y/scale,"button",type==503?"none":b,"buttons",buttons,"clickCount",type==501||type==502?1:0));}
        case 5 -> {int x=in.readInt(),y=in.readInt(),rotation=in.readInt();command("Input.dispatchMouseEvent",obj("type","mouseWheel","x",x/scale,"y",y/scale,"deltaX",0,"deltaY",rotation));}
        case 6 -> {int key=in.readInt(),mods=in.readInt();boolean down=in.readBoolean();int m=((mods&64)!=0?8:0)|((mods&128)!=0?2:0)|((mods&256)!=0?4:0)|((mods&512)!=0?1:0);String name=switch(key){case 10->"Enter";case 8->"Backspace";case 9->"Tab";case 27->"Escape";case 37->"ArrowLeft";case 38->"ArrowUp";case 39->"ArrowRight";case 40->"ArrowDown";case 127->"Delete";default->key>=32&&key<127?String.valueOf((char)key):"";};command("Input.dispatchKeyEvent",obj("type",down?"rawKeyDown":"keyUp","windowsVirtualKeyCode",key==10?13:key==127?46:key,"key",name,"modifiers",m));if(down&&key==10)command("Input.dispatchKeyEvent",obj("type","char","text","\r","key","Enter","windowsVirtualKeyCode",13));}
        case 7 -> {String value=in.readUTF();value.codePoints().forEach(cp->{String text=new String(Character.toChars(cp));command("Input.dispatchKeyEvent",obj("type","char","text",text,"unmodifiedText",text,"key",text));});}
        case 8 -> {visible=in.readBoolean();if(visible){cast();command("Page.bringToFront",obj());}else{buttons=0;frame.set(null);eval("document.querySelectorAll('video,audio').forEach(e=>e.pause())");command("Page.stopScreencast",obj());}}
        case 9 -> {host=in.readUTF();String app=in.readUTF();if(!application.equals(app)){application=app;resetHistory();}}case 12 -> resetHistory();case 10 -> history(1);
        case 11 -> {width=in.readInt();height=in.readInt();double zoom=in.readDouble();if(width<1||height<1||width>4096||height>4096||!Double.isFinite(zoom))throw new IOException("Invalid viewport");scale=Math.pow(1.2,zoom);command("Page.stopScreencast",obj());resize();if(visible)cast();}
        default -> throw new IOException("Unknown command");
    }}
    private synchronized void writeFrame(String data)throws IOException{
        BufferedImage image=ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(data)));if(image==null)return;
        int w=image.getWidth(),h=image.getHeight();if(w!=width||h!=height)return;byte[] rgba=new byte[w*h*4];
        if(image.getType()==BufferedImage.TYPE_3BYTE_BGR&&image.getRaster().getDataBuffer() instanceof java.awt.image.DataBufferByte buffer&&buffer.getOffset()==0&&buffer.getData().length==w*h*3){
            byte[] bgr=buffer.getData();for(int i=0,j=0;i<bgr.length;i+=3){rgba[j++]=bgr[i+2];rgba[j++]=bgr[i+1];rgba[j++]=bgr[i];rgba[j++]=(byte)255;}
        }else{int[] pixels=image.getRGB(0,0,w,h,null,0,w);for(int i=0,j=0;i<pixels.length;i++){int c=pixels[i];rgba[j++]=(byte)(c>>16);rgba[j++]=(byte)(c>>8);rgba[j++]=(byte)c;rgba[j++]=(byte)255;}}
        out.writeByte(1);out.writeInt(w);out.writeInt(h);out.write(rgba);out.flush();
    }
    static void run()throws Exception{
        try(PhoneChromeRuntime runtime=new PhoneChromeRuntime();Socket socket=new Socket(InetAddress.getLoopbackAddress(),Integer.parseInt(System.getProperty("phone.port")))){
            Runtime.getRuntime().addShutdownHook(new Thread(runtime::close,"Phone Chrome shutdown"));socket.setTcpNoDelay(true);runtime.out=new DataOutputStream(new BufferedOutputStream(socket.getOutputStream(),262144));runtime.out.writeUTF(System.getProperty("phone.token"));runtime.out.flush();runtime.text(2,"Запуск Chrome…");runtime.start(PhoneChromeDistribution.resolve(v->runtime.text(2,v)));
            Thread writer=new Thread(()->{try{while(!runtime.closed){runtime.flushEvents();String latest=runtime.frame.getAndSet(null);if(runtime.visible&&latest!=null)runtime.writeFrame(latest);runtime.out.writeByte(4);runtime.out.flush();Thread.sleep(runtime.visible?2:100);}}catch(Exception e){try{socket.close();}catch(IOException ignored){}}},"Chrome frames");writer.setDaemon(true);writer.start();
            DataInputStream in=new DataInputStream(new BufferedInputStream(socket.getInputStream()));try{while(!runtime.closed)runtime.control(in);}catch(EOFException ignored){}
        }
    }
    @Override public void close(){closed=true;if(ws!=null)ws.abort();if(chrome!=null){chrome.descendants().forEach(ProcessHandle::destroy);chrome.destroy();}replies.values().forEach(f->f.completeExceptionally(new IOException("Chrome closed")));}
}
