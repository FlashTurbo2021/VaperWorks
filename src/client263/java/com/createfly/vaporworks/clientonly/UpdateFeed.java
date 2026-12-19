package com.createfly.vaporworks.clientonly;

import com.google.gson.*;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

/** Public release metadata only. No player, server or account data is transmitted. */
public final class UpdateFeed {
    public record Release(String version,String date,List<String> changes,String download) {}
    public record State(boolean checking,String error,List<Release> releases) {}
    public static volatile State state=new State(false,"",List.of());
    private static long nextCheck;
    private static final ExecutorService IO=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"VaperWorks updates");t.setDaemon(true);return t;});
    private static final HttpClient HTTP=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).followRedirects(HttpClient.Redirect.NEVER).build();
    public static synchronized void check(String target,boolean author,boolean manual){
        if(Distribution.CURSEFORGE){state=new State(false,"Обновления — на странице CurseForge",List.of());return;}
        long now=System.currentTimeMillis();if(state.checking()||now<nextCheck)return;
        nextCheck=now+(manual?10_000:3_600_000);state=new State(true,"",state.releases());
        IO.execute(()->{try{
            var request=HttpRequest.newBuilder(URI.create("https://nefthelp.ru/updates.json")).timeout(Duration.ofSeconds(10)).GET().build();
            var response=HTTP.send(request,HttpResponse.BodyHandlers.ofInputStream());
            try(var body=response.body()){
                if(response.statusCode()!=200)throw new IllegalArgumentException("HTTP "+response.statusCode());
                byte[] data=body.readNBytes(131073);if(data.length>131072)throw new IllegalArgumentException("Feed too large");
                var releases=parse(new String(data,java.nio.charset.StandardCharsets.UTF_8),target,author);
                state=new State(false,"",releases);
            }
        }catch(Exception e){state=new State(false,"Не удалось проверить. Попробуйте позже",state.releases());synchronized(UpdateFeed.class){nextCheck=System.currentTimeMillis()+10_000;}}});
    }
    public static synchronized void manual(String target,boolean author){if(!state.checking()){nextCheck=0;check(target,author,true);}}
    public static List<Release> parse(String json,String target,boolean author){
        var out=new ArrayList<Release>();var root=JsonParser.parseString(json).getAsJsonObject();
        for(var item:root.getAsJsonArray("releases")){
            var r=item.getAsJsonObject();String version=r.get("version").getAsString();parts(version);
            if(!r.getAsJsonObject("downloads").has(target))continue;
            String link=r.getAsJsonObject("downloads").getAsJsonObject(target).get(author?"author":"standard").getAsString();
            URI uri=URI.create(link);if(!"https".equals(uri.getScheme())||!"nefthelp.ru".equals(uri.getHost())||uri.getUserInfo()!=null||uri.getPort()!=-1||!uri.getPath().startsWith("/downloads/")||!uri.getPath().endsWith(".jar"))throw new IllegalArgumentException("Invalid release URL");
            var changes=new ArrayList<String>();for(var c:r.getAsJsonArray("changes")){String text=c.getAsString();if(text.length()>1000||changes.size()>=40)throw new IllegalArgumentException("Invalid changes");changes.add(text);}
            out.add(new Release(version,r.get("date").getAsString(),List.copyOf(changes),link));if(out.size()>=20)break;
        }
        out.sort((a,b)->compare(b.version(),a.version()));return List.copyOf(out);
    }
    private static int[] parts(String v){String core=v.split("[-+]",2)[0];if(!core.matches("[0-9]{1,6}\\.[0-9]{1,6}\\.[0-9]{1,6}"))throw new IllegalArgumentException("Invalid version");return Arrays.stream(core.split("\\.")).mapToInt(Integer::parseInt).toArray();}
    public static int compare(String a,String b){int[] x=parts(a),y=parts(b);for(int i=0;i<3;i++){int c=Integer.compare(x[i],y[i]);if(c!=0)return c;}return 0;}
    public static Release available(String installed){return state.releases().stream().filter(r->compare(r.version(),installed)>0).findFirst().orElse(null);}
}
