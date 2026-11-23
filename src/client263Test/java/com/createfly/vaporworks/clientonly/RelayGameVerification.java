package com.createfly.vaporworks.clientonly;
import com.google.gson.*;
import java.nio.file.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
/** Real client transport against a separate signed peer; never included in release. */
final class RelayGameVerification implements AutoCloseable {
    private Process process;private Identity peer;private URI endpoint;
    private static final HttpClient HTTP=HttpClient.newHttpClient();
    void start(Path directory)throws Exception{
        Files.createDirectories(directory);peer=new Identity(directory.resolve("peer"));
        int port;try(var socket=new java.net.ServerSocket(0)){port=socket.getLocalPort();}
        Path script=Path.of("relay/server.py").toAbsolutePath();
        if(!Files.exists(script))script=Path.of("../../..", "relay/server.py").toAbsolutePath().normalize();
        process=new ProcessBuilder("python3",script.toString(),"--port",Integer.toString(port),"--database",directory.resolve("relay.sqlite3").toString()).redirectErrorStream(true).redirectOutput(directory.resolve("relay.log").toFile()).start();
        endpoint=URI.create("http://127.0.0.1:"+port+"/api");
        boolean ready=false;for(int i=0;i<100;i++){try{request("sync",null);ready=true;break;}catch(java.io.IOException e){Thread.sleep(20);}}
        if(!ready)throw new AssertionError("Fixture relay did not start");
        RelayClient.configure(endpoint.toString());
    }
    JsonObject request(String op,String body)throws Exception{
        JsonObject p=new JsonObject();p.addProperty("op",op);p.addProperty("room","127.0.0.1:25589");p.addProperty("nick","RelayPeer");p.addProperty("uuid","ce2ef658-9d62-4e6a-9535-aac32bb6e5ec");p.addProperty("dimension","minecraft:overworld");
        if(body!=null){p.addProperty("target",RelayClient.account);p.addProperty("body",body);}
        if(op.equals("puff")){p.addProperty("phase",body);p.addProperty("device","emitter_203|mint|25W");p.addProperty("ticks",40);}
        String payload=Base64.getEncoder().encodeToString(p.toString().getBytes(StandardCharsets.UTF_8)),nonce=UUID.randomUUID().toString();long stamp=System.currentTimeMillis()/1000;
        JsonObject e=new JsonObject();e.addProperty("key",peer.publicKey());e.addProperty("timestamp",stamp);e.addProperty("nonce",nonce);e.addProperty("payload",payload);e.addProperty("signature",peer.sign(stamp+"\n"+nonce+"\n"+payload));
        var r=HTTP.send(HttpRequest.newBuilder(endpoint).timeout(java.time.Duration.ofSeconds(10)).POST(HttpRequest.BodyPublishers.ofString(e.toString())).build(),HttpResponse.BodyHandlers.ofString());
        if(r.statusCode()!=200)throw new AssertionError(r.body());return JsonParser.parseString(r.body()).getAsJsonObject();
    }
    String account()throws Exception{return peer.account();}
    boolean received(String text)throws Exception{return request("sync",null).getAsJsonArray("messages").asList().stream().anyMatch(e->e.getAsJsonObject().get("body").getAsString().equals(text));}
    public void close(){if(process!=null)process.destroy();}
}
