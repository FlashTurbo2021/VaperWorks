package com.createfly.vaporworks.clientonly;

import com.google.gson.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.spec.*;
import java.net.*;
import java.net.http.*;
import java.util.*;

/** Regression coverage for persisted names, key recovery, and the actual HTTP relay protocol. */
public final class ClientOnlyTest {
    private static int checks;
    private static void check(boolean value,String reason){checks++;if(!value)throw new AssertionError(reason);}
    public static void main(String[] args)throws Exception{
        Set<String> aliases=new HashSet<>();
        for(var m:Catalog.MODELS){
            check(aliases.add(m.alias().toLowerCase(Locale.ROOT)),"Duplicate alias "+m.alias());
            for(var f:Catalog.FLAVORS){
                String name=Catalog.name(m,f,m.watts());check(name.length()<=50,"Anvil name too long "+name);
                var d=Catalog.parse(name);check(d!=null&&d.model().equals(m),"Model roundtrip "+name);
                if(m.max()>0){check(d.flavor().equals(f),"Flavor roundtrip "+name);check(d.watts()==m.watts(),"Watts roundtrip "+name);}
            }
        }
        check(Catalog.parse("XROS 4 | Мята | 999W").watts()==25,"Watts upper limit");
        check(Catalog.parse("XROS 4 | Мята | 0W").watts()==5,"Watts lower limit");
        check(Catalog.parse("nova_disposable | Мята | 200W").watts()==18,"Disposable fixed power");
        for(String bad:List.of("iron_ingot","XROS 4 | nope | 20W","XROS 4 | Мята | -5W","XROS 4 | Мята | NaNW","XROS 4 | Мята | 20W | extra"))check(Catalog.parse(bad)==null,"Reject malformed name "+bad);
        Path temp=Files.createTempDirectory("vaporworks-verification-");
        try{
            Identity alice=new Identity(temp.resolve("alice")),restored=new Identity(temp.resolve("alice")),bob=new Identity(temp.resolve("bob")),eve=new Identity(temp.resolve("eve"));
            check(alice.account().equals(restored.account()),"Identity persists");check(!alice.account().equals(bob.account()),"Identity uniqueness");
            Signature verifier=Signature.getInstance("Ed25519");verifier.initVerify(KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(alice.publicKey()))));verifier.update("challenge".getBytes(StandardCharsets.UTF_8));check(verifier.verify(Base64.getDecoder().decode(alice.sign("challenge"))),"JDK signature verification");
            Files.writeString(temp.resolve("alice/identity.properties"),"public=broken\nprivate=broken\n");boolean broken=false;try{new Identity(temp.resolve("alice"));}catch(Exception expected){broken=true;}check(broken,"Corrupt identity must not silently reset");
            relay(temp,alice,bob,eve);
        }finally{try(var paths=Files.walk(temp)){for(Path p:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
        System.out.println("Client-only verification: "+checks+" checks passed; "+Catalog.MODELS.size()+" models / "+Catalog.FLAVORS.size()+" flavors; real HTTP relay tested");
    }
    private static URI endpoint;private static final HttpClient HTTP=HttpClient.newHttpClient();
    private static JsonObject payload(String op,String room){var p=new JsonObject();p.addProperty("op",op);p.addProperty("room",room);p.addProperty("nick",op);p.addProperty("uuid",UUID.randomUUID().toString());p.addProperty("dimension","minecraft:overworld");return p;}
    private static String envelope(Identity id,JsonObject p)throws Exception{
        String body=Base64.getEncoder().encodeToString(p.toString().getBytes(StandardCharsets.UTF_8)),nonce=UUID.randomUUID().toString();long time=System.currentTimeMillis()/1000;
        var o=new JsonObject();o.addProperty("key",id.publicKey());o.addProperty("timestamp",time);o.addProperty("nonce",nonce);o.addProperty("payload",body);o.addProperty("signature",id.sign(time+"\n"+nonce+"\n"+body));return o.toString();
    }
    private static HttpResponse<String> raw(String body)throws Exception{return HTTP.send(HttpRequest.newBuilder(endpoint).timeout(java.time.Duration.ofSeconds(3)).header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build(),HttpResponse.BodyHandlers.ofString());}
    private static JsonObject request(Identity id,JsonObject p)throws Exception{var r=raw(envelope(id,p));if(r.statusCode()!=200)throw new AssertionError(r.body());return JsonParser.parseString(r.body()).getAsJsonObject();}
    private static void relay(Path temp,Identity a,Identity b,Identity e)throws Exception{
        int port;try(var socket=new java.net.ServerSocket(0)){port=socket.getLocalPort();}endpoint=URI.create("http://127.0.0.1:"+port+"/api");
        Process server=new ProcessBuilder("python3","relay/server.py","--port",String.valueOf(port),"--database",temp.resolve("relay.sqlite3").toString()).redirectErrorStream(true).redirectOutput(temp.resolve("relay.log").toFile()).start();
        try{
            boolean ready=false;for(int i=0;i<100;i++){try{request(a,payload("sync","play.neft.games"));ready=true;break;}catch(java.io.IOException ex){Thread.sleep(50);}}
            check(ready,"Relay starts");
            request(b,payload("sync","play.neft.games:25565"));request(e,payload("sync","other.example"));
            var p=payload("message","play.neft.games");p.addProperty("target",b.account());p.addProperty("body","Привет, мир 🌫");request(a,p);
            var received=request(b,payload("sync","play.neft.games"));check(received.getAsJsonArray("messages").size()==1,"Private message delivered");check(received.getAsJsonArray("messages").get(0).getAsJsonObject().get("body").getAsString().equals("Привет, мир 🌫"),"Unicode preserved");
            check(request(b,payload("sync","other.example")).getAsJsonArray("messages").isEmpty(),"Same identity on another server cannot see room history");
            check(request(e,payload("sync","play.neft.games")).getAsJsonArray("messages").isEmpty(),"Unrelated user cannot read DM");
            var forbidden=payload("message","other.example");forbidden.addProperty("target",a.account());forbidden.addProperty("body","cross room");check(raw(envelope(e,forbidden)).statusCode()!=200,"Cross-server recipient rejected");
            var group=payload("group","play.neft.games");group.addProperty("name","Дымная группа");var members=new JsonArray();members.add(b.account());group.add("members",members);var result=request(a,group);String gid=result.getAsJsonArray("groups").get(0).getAsJsonObject().get("id").getAsString();
            var gp=payload("message","play.neft.games");gp.addProperty("target",gid);gp.addProperty("body","для группы");request(a,gp);
            check(request(b,payload("sync","play.neft.games")).getAsJsonArray("messages").size()==2,"Group member receives history");
            check(request(e,payload("sync","play.neft.games")).getAsJsonArray("groups").isEmpty(),"Non-member cannot discover private group");check(raw(envelope(e,gp)).statusCode()!=200,"Non-member cannot post");
            var leave=payload("leave","play.neft.games");leave.addProperty("target",gid);request(b,leave);check(request(b,payload("sync","play.neft.games")).getAsJsonArray("messages").size()==1,"Leaving revokes group history access on server");
            var puff=payload("puff","play.neft.games");puff.addProperty("device","XROS 4 | Мята | 18W");puff.addProperty("ticks",60);puff.addProperty("phase","end");request(a,puff);
            check(request(b,payload("sync","play.neft.games")).getAsJsonArray("events").size()==1,"Puff relayed in room");check(request(b,payload("sync","other.example")).getAsJsonArray("events").isEmpty(),"Puff isolated across servers");
            String signed=envelope(a,payload("sync","play.neft.games"));check(raw(signed).statusCode()==200,"Signed request accepted");check(raw(signed).statusCode()!=200,"Replay rejected");
            var tampered=JsonParser.parseString(envelope(a,payload("sync","play.neft.games"))).getAsJsonObject();tampered.addProperty("payload",Base64.getEncoder().encodeToString(payload("sync","other.example").toString().getBytes(StandardCharsets.UTF_8)));check(raw(tampered.toString()).statusCode()!=200,"Signature tampering rejected");
            server.destroy();server.waitFor();server=new ProcessBuilder("python3","relay/server.py","--port",String.valueOf(port),"--database",temp.resolve("relay.sqlite3").toString()).redirectErrorStream(true).redirectOutput(temp.resolve("relay-restart.log").toFile()).start();
            boolean persisted=false;for(int i=0;i<100;i++){try{persisted=request(b,payload("sync","play.neft.games")).getAsJsonArray("messages").size()==1;break;}catch(java.io.IOException ex){Thread.sleep(50);}}check(persisted,"Messages survive relay restart");
        }finally{server.destroy();if(!server.waitFor(5,java.util.concurrent.TimeUnit.SECONDS))server.destroyForcibly();}
    }
}
