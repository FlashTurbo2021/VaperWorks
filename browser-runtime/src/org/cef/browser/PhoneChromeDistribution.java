package org.cef.browser;

import com.google.gson.*;
import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.function.Consumer;
import org.apache.commons.compress.archivers.zip.*;

/** Downloads an isolated official Chrome for Testing only when Chrome is absent. */
final class PhoneChromeDistribution {
    static Path resolve(Consumer<String> status)throws Exception{
        Path installed=PhoneChromeRuntime.executable();if(installed!=null)return installed;
        Path root=Path.of("managed-chrome").toAbsolutePath();Files.createDirectories(root);
        Path marker=root.resolve("installed.properties");Properties config=new Properties();
        if(Files.isRegularFile(marker)){try(InputStream in=Files.newInputStream(marker)){config.load(in);}Path ready=root.resolve(config.getProperty("binary","")).normalize();if(ready.startsWith(root)&&Files.isExecutable(ready)&&Files.isRegularFile(ready))return ready;}
        String os=System.getProperty("os.name").toLowerCase(Locale.ROOT),arch=System.getProperty("os.arch").toLowerCase(Locale.ROOT);boolean arm=arch.equals("aarch64")||arch.equals("arm64");
        String platform=os.contains("win")?(arch.contains("64")?"win64":"win32"):os.contains("mac")?(arm?"mac-arm64":"mac-x64"):os.contains("linux")?(arm?"linux-arm64":"linux64"):"";
        if(platform.isEmpty())throw new IOException("Установите Google Chrome для этой системы");
        status.accept("Подготовка браузера с видеокодеками…");
        HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(20)).followRedirects(HttpClient.Redirect.NORMAL).build();
        HttpResponse<String> manifest=http.send(HttpRequest.newBuilder(URI.create("https://googlechromelabs.github.io/chrome-for-testing/last-known-good-versions-with-downloads.json")).timeout(Duration.ofSeconds(30)).build(),HttpResponse.BodyHandlers.ofString());
        if(manifest.statusCode()!=200)throw new IOException("Не удалось получить Chrome: HTTP "+manifest.statusCode());
        JsonObject stable=JsonParser.parseString(manifest.body()).getAsJsonObject().getAsJsonObject("channels").getAsJsonObject("Stable");
        String url="";for(JsonElement item:stable.getAsJsonObject("downloads").getAsJsonArray("chrome")){JsonObject o=item.getAsJsonObject();if(o.get("platform").getAsString().equals(platform)){url=o.get("url").getAsString();break;}}
        if(!url.startsWith("https://storage.googleapis.com/chrome-for-testing-public/"))throw new IOException("Chrome недоступен для "+platform);
        Path stage=Files.createTempDirectory(root,"runtime-");boolean complete=false;
        try{
            Path archive=stage.resolve("chrome.zip");HttpResponse<InputStream> download=http.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMinutes(10)).build(),HttpResponse.BodyHandlers.ofInputStream());
            if(download.statusCode()!=200){download.body().close();throw new IOException("Загрузка Chrome: HTTP "+download.statusCode());}
            try(InputStream in=download.body();OutputStream out=Files.newOutputStream(archive)){byte[] buffer=new byte[131072];long total=0,next=0;int n;while((n=in.read(buffer))!=-1){total+=n;if(total>536870912L)throw new IOException("Chrome archive too large");out.write(buffer,0,n);if(total>=next){status.accept("Загрузка браузера · "+total/1048576+" МБ");next=total+1048576;}}}
            status.accept("Установка браузера…");long expanded=0;Map<Path,Path> links=new LinkedHashMap<>();
            try(ZipArchiveInputStream zip=new ZipArchiveInputStream(Files.newInputStream(archive))){ZipArchiveEntry entry;byte[] buffer=new byte[131072];while((entry=zip.getNextEntry())!=null){Path dest=stage.resolve(entry.getName()).normalize();if(!dest.startsWith(stage))throw new IOException("Unsafe Chrome archive path");if(entry.isDirectory()){Files.createDirectories(dest);continue;}Files.createDirectories(dest.getParent());if(entry.isUnixSymlink()){Path target=Path.of(new String(zip.readNBytes(4096),java.nio.charset.StandardCharsets.UTF_8));if(target.isAbsolute()||!dest.getParent().resolve(target).normalize().startsWith(stage))throw new IOException("Unsafe Chrome symlink");links.put(dest,target);continue;}try(OutputStream out=Files.newOutputStream(dest)){int n;while((n=zip.read(buffer))!=-1){expanded+=n;if(expanded>2147483648L)throw new IOException("Chrome distribution too large");out.write(buffer,0,n);}}String name=dest.getFileName().toString();if(!os.contains("win")&&(name.equals("chrome")||name.equals("chrome_crashpad_handler")||name.equals("chrome_sandbox")||dest.toString().contains("/Contents/MacOS/")))dest.toFile().setExecutable(true,false);}}
            for(var link:links.entrySet())Files.createSymbolicLink(link.getKey(),link.getValue());
            Path binary=stage.resolve("chrome-"+platform).resolve(os.contains("win")?"chrome.exe":os.contains("mac")?"Google Chrome for Testing.app/Contents/MacOS/Google Chrome for Testing":"chrome");
            if(!Files.isRegularFile(binary)||!Files.isExecutable(binary))throw new IOException("Chrome executable missing");
            Files.delete(archive);config.setProperty("binary",root.relativize(binary).toString());config.setProperty("version",stable.get("version").getAsString());Path temp=root.resolve("installed.properties.tmp");try(OutputStream out=Files.newOutputStream(temp)){config.store(out,"Official isolated Chrome for Testing");}Files.move(temp,marker,StandardCopyOption.REPLACE_EXISTING);complete=true;return binary;
        }finally{if(!complete){try(var paths=Files.walk(stage)){for(Path p:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}}
    }
}
