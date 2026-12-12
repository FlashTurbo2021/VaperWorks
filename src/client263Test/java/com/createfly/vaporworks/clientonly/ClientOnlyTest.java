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
        com.createfly.vaporworks.effects.RecoveryRulesTest.run();
        RingtoneAudioTest.run();
        BoomboxAudioTest.run();
        UpdateFeedTest.run();
        PhotoMessagesTest.run();
        HoseCurveTest.run();
        for(String shape:List.of("cloud","ring","heart","spiral")){
            var points=SmokeShape.points(shape);check(points.size()==64,"Bounded smoke geometry");
            for(var point:points)check(Double.isFinite(point.x())&&Double.isFinite(point.y())&&Double.isFinite(point.z())&&Math.abs(point.x())<=1.2&&Math.abs(point.y())<=1.2&&Math.abs(point.z())<=1.2,"Finite bounded smoke point");
        }
        check(SmokeShape.points("unknown").isEmpty(),"Unknown smoke shape rejected");
        for(var flavor:Catalog.FLAVORS)if(!SmokeShape.flavor(flavor.id()).equals("cloud")){
            var model=Catalog.MODELS.stream().filter(m->m.kind().equals("emitter")).findFirst().orElseThrow();
            String name=Catalog.name(model,flavor,model.watts());check(name.length()<=50&&Catalog.parse(name).flavor().id().equals(flavor.id()),"Shaped liquid survives vanilla rename codec");
        }
        var shashlik=Catalog.parse("Шашлыки");check(shashlik!=null&&shashlik.model().kind().equals("food"),"Shashlik has edible base");
        for(String meat:List.of("porkchop","cooked_porkchop","beef","cooked_beef","chicken","cooked_chicken","mutton","cooked_mutton","rabbit","cooked_rabbit","cod","cooked_cod","salmon","cooked_salmon","tropical_fish","pufferfish","rotten_flesh"))check(Catalog.acceptsBase(shashlik.model(),"minecraft:"+meat),"Shashlik accepts "+meat);
        for(String wrong:List.of("minecraft:iron_ingot","minecraft:stone","minecraft:bread","other:beef"))check(!Catalog.acceptsBase(shashlik.model(),wrong),"Shashlik rejects "+wrong);
        for(String removed:List.of("vessel_bowl","vessel_coal","vessel_tongs","coil","infinite_coil","empty_pod","vessel_ash","rolling_paper","centaurus_m200_frame","cell_tower","effect_stick_butt","boombox_black_pressed_power"))check(Catalog.parse(removed)==null,"Unused item removed "+removed);
        for(String kept:List.of("outlets","thelyphon","word_blyat","word_nakhuy","word_pokhuy","word_suka"))check(Catalog.parse(kept)!=null,"Decorative item retained "+kept);

        Path musicTest=Files.createTempDirectory("vaporworks-music-");
        Path source=musicTest.resolve("original.WAV");Files.write(source,new byte[]{1,2,3});
        var library=new MusicLibrary(musicTest.resolve("library"));var track=library.add(source,"  Исполнитель — Песня  ");
        Files.delete(source);
        check(Files.size(library.file(track))==3,"Imported audio survives source deletion");
        check(new MusicLibrary(musicTest.resolve("library")).tracks().getFirst().title().equals("Исполнитель — Песня"),"Library titles persist across instances");
        Path secondSource=musicTest.resolve("second.wav");Files.write(secondSource,new byte[]{4,5});
        var secondTrack=library.add(secondSource,"Second");library.move(secondTrack.id(),-1);library.rename(track.id(),"Renamed");
        var reopened=new MusicLibrary(musicTest.resolve("library"));
        check(reopened.tracks().getFirst().id().equals(secondTrack.id()),"Track order persists");
        check(reopened.tracks().getLast().title().equals("Renamed"),"Edited title persists");
        library.move(secondTrack.id(),-1);check(library.tracks().getFirst().id().equals(secondTrack.id()),"Move clamps at first row");
        library.remove(secondTrack.id());
        Path unsupported=musicTest.resolve("bad.txt");Files.writeString(unsupported,"bad");
        boolean rejected=false;try{library.add(unsupported,"bad");}catch(java.io.IOException expected){rejected=true;}check(rejected,"Unsupported audio rejected");
        library.remove(track.id());check(library.tracks().isEmpty(),"Removed audio leaves library");
        check(Files.exists(musicTest.resolve("library/removed").resolve(track.file())),"Removed audio is recoverable");
        check(VulkanTextureUploads.validImageIndex(0,4),"First swapchain image is valid");
        check(VulkanTextureUploads.validImageIndex(3,4),"Last swapchain image is valid");
        check(!VulkanTextureUploads.validImageIndex(4,4),"Image past swapchain end is rejected");
        check(!VulkanTextureUploads.validImageIndex(-1,4),"Negative swapchain image is rejected");
        check(!VulkanTextureUploads.validImageIndex(32649,4),"Reported crash index is rejected");
        check(!VulkanTextureUploads.validImageIndex(0,0),"Empty swapchain defers uploads");
        check(ClientVisualToken.envelope(0,600)==0,"Snus begins with zero visual intensity");
        check(ClientVisualToken.envelope(100,0)==0,"Snus ends with zero visual intensity");
        check(ClientVisualToken.envelope(30,570)==1,"Snus reaches full intensity smoothly");
        for(int t=0;t<=600;t++){float v=ClientVisualToken.envelope(t,600-t);check(Float.isFinite(v)&&v>=0&&v<=1,"Snus envelope bounded "+t);}
        for(var m:Catalog.MODELS){check(!m.id().contains("juice")&&!m.id().contains("tobacco"),"Liquids and tobacco are not client items");}
        for(var m:Catalog.MODELS)if(m.kind().equals("visual_token")){check(!m.smokes(),"Snus must not emit smoke");check((ClientVisualToken.color(m.id())&0xff000000)==0,"Snus palette is RGB");}
        for(var m:Catalog.MODELS)if(m.kind().equals("hose")||m.kind().equals("vessel")){var name=Catalog.name(m,Catalog.FLAVORS.get(1),80);check(!name.endsWith("W"),"Hookah equipment has no watts in name");check(Catalog.parse(name).watts()==0,"Hookah equipment has no power");if(m.kind().equals("vessel"))check(Catalog.parse(name).flavor().equals(Catalog.FLAVORS.get(1)),"Hookah keeps smoke flavor");}
        Set<String> phones=Set.of("handset_001","handset_002","handset_003","handset_004","handset_005","handset_006",
                "handset_007","handset_008","handset_009","handset_010","handset_011","handset_012","handset_013","handset_014");
        for(var m:Catalog.MODELS)check(m.kind().equals("phone")==phones.contains(m.id()),"Only supported handset variants open the phone: "+m.id());
        check(Catalog.parse("Mi 9T Pro").model().id().equals("handset_014")
                && Catalog.parse("Xiaomi Mi 9T Pro").model().id().equals("handset_014"), "Mi 9T Pro anvil aliases");
        var handset = new com.createfly.vaporworks.client.PhoneHandset("handset_014", 0x34363b, null);
        var appearance = new JsonObject();
        appearance.add("handset", handset.encode());
        check(handset.equals(com.createfly.vaporworks.client.PhoneHandset.decode(appearance)), "Call handset appearance round trip");
        appearance.getAsJsonObject("handset").addProperty("model", "minecraft:diamond");
        check(com.createfly.vaporworks.client.PhoneHandset.decode(appearance) == null, "Reject unknown call handset");
        Set<String> aliases=new HashSet<>();
        for(var m:Catalog.MODELS){
            check(aliases.add(m.alias().toLowerCase(Locale.ROOT)),"Duplicate alias "+m.alias());
            for(var f:Catalog.FLAVORS){
                String name=Catalog.name(m,f,m.watts());check(name.length()<=50,"Anvil name too long "+name);
                var d=Catalog.parse(name);check(d!=null&&d.model().equals(m),"Model roundtrip "+name);
                if(m.powered()){check(d.flavor().equals(f),"Flavor roundtrip "+name);check(d.watts()==m.watts(),"Watts roundtrip "+name);}
            }
        }
        check(Catalog.parse("emitter_202 | Мята | 999W").watts()==25,"Watts upper limit");
        check(Catalog.parse("emitter_202 | Мята | 0W").watts()==5,"Watts lower limit");
        check(Catalog.parse("emitter_039 | Мята | 200W").watts()==18,"Disposable fixed power");
        for(String bad:List.of("iron_ingot","emitter_202 | nope | 20W","emitter_202 | Мята | -5W","emitter_202 | Мята | NaNW","emitter_202 | Мята | 20W | extra"))check(Catalog.parse(bad)==null,"Reject malformed name "+bad);
        var catalogResource=ClientOnlyTest.class.getResourceAsStream("/assets/vaporworks/client_catalog.json");
        String catalogJson=new String(catalogResource.readAllBytes(),StandardCharsets.UTF_8);
        var overridden=JsonParser.parseString(catalogJson).getAsJsonObject();
        var first=overridden.getAsJsonArray("models").get(0).getAsJsonObject();
        var extra=new JsonArray();extra.add("Custom device");extra.add("Свой предмет");first.add("aliases",extra);
        Catalog.reload(new java.io.StringReader(overridden.toString()));
        check(Catalog.parse("Custom device")!=null&&Catalog.parse("Свой предмет")!=null,"Resource aliases in both languages");
        Catalog.reload(new java.io.StringReader(catalogJson));
        check(Catalog.parse("Custom device")==null,"Removed pack clears aliases");
        int modelCount=Catalog.MODELS.size();
        try {Catalog.reload(new java.io.StringReader("{models:[],flavors:[]}"));throw new AssertionError("Empty catalog accepted");}catch(IllegalArgumentException expected){}
        check(Catalog.MODELS.size()==modelCount,"Invalid catalog preserves previous snapshot");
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
    private static void contacts(Identity a,Identity b,String room)throws Exception{
        String uuid=UUID.randomUUID().toString();var sync=payload("sync",room);sync.addProperty("uuid",uuid);request(b,sync);
        var invite=payload("contact_request",room);invite.addProperty("targetUuid",uuid);request(a,invite);
        var accept=payload("contact_accept",room);accept.addProperty("target",a.account());request(b,accept);
    }
    private static void relay(Path temp,Identity a,Identity b,Identity e)throws Exception{
        int port;try(var socket=new java.net.ServerSocket(0)){port=socket.getLocalPort();}endpoint=URI.create("http://127.0.0.1:"+port+"/api");
        Process server=new ProcessBuilder("python3","relay/server.py","--port",String.valueOf(port),"--database",temp.resolve("relay.sqlite3").toString()).redirectErrorStream(true).redirectOutput(temp.resolve("relay.log").toFile()).start();
        try{
            boolean ready=false;for(int i=0;i<100;i++){try{request(a,payload("sync","play.neft.games"));ready=true;break;}catch(java.io.IOException ex){Thread.sleep(50);}}
            check(ready,"Relay starts");
            check(request(a,payload("sync","play.neft.games")).getAsJsonArray("recoveryRules").isEmpty(),"Absent recovery policy denies all");
            Path policy=temp.resolve("recovery-rules.json");
            Files.writeString(policy,"{\"play.neft.games\":[\"{medical:1b}\",\"{medical:2b}\"]}");
            check(request(a,payload("sync","play.neft.games:25565")).getAsJsonArray("recoveryRules").size()==2,"Cloud recovery policy reloads without restart");
            check(request(e,payload("sync","other.example")).getAsJsonArray("recoveryRules").isEmpty(),"Recovery policy isolated by server");
            Files.writeString(policy,"invalid json");
            check(request(a,payload("sync","play.neft.games")).getAsJsonArray("recoveryRules").isEmpty(),"Malformed recovery policy fails closed");
            Files.writeString(policy,"{\"play.neft.games\":[]}");
            check(request(a,payload("sync","play.neft.games")).getAsJsonArray("recoveryRules").isEmpty(),"Empty recovery policy revokes permissions");

            request(b,payload("sync","play.neft.games:25565"));request(e,payload("sync","other.example"));
            contacts(a,b,"play.neft.games");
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
            var puff=payload("puff","play.neft.games");puff.addProperty("device","emitter_202 | Мята | 18W");puff.addProperty("ticks",60);puff.addProperty("phase","end");request(a,puff);
            check(request(b,payload("sync","play.neft.games")).getAsJsonArray("events").size()==1,"Puff relayed in room");check(request(b,payload("sync","other.example")).getAsJsonArray("events").isEmpty(),"Puff isolated across servers");
            var binding=payload("puff","play.neft.games");String frame=UUID.randomUUID().toString();binding.addProperty("phase","bind");binding.addProperty("device","Трубка");binding.addProperty("hookah",frame);request(a,binding);
            var bindings=request(b,payload("sync","play.neft.games")).getAsJsonArray("events");check(bindings.asList().stream().anyMatch(v->{var body=JsonParser.parseString(v.getAsJsonObject().get("body").getAsString()).getAsJsonObject();return body.get("phase").getAsString().equals("bind")&&body.get("hookah").getAsString().equals(frame);}),"Relay preserves vessel connection identity");
            String boxName=Catalog.MODELS.stream().filter(m->m.kind().equals("boombox")).findFirst().orElseThrow().id();
            for(String phase:List.of("bind","cancel")){
                var carry=payload("puff","play.neft.games");carry.addProperty("device",boxName);carry.addProperty("phase",phase);var visual=new JsonObject();visual.addProperty("on",true);visual.addProperty("paused",false);visual.addProperty("title","Проверка бумбокса");visual.addProperty("seconds",42);visual.addProperty("amplitude",.65);visual.addProperty("strap",0xc82040);carry.add("boombox",visual);request(a,carry);
                check(request(b,payload("sync","play.neft.games")).getAsJsonArray("events").asList().stream().anyMatch(v->{var body=JsonParser.parseString(v.getAsJsonObject().get("body").getAsString()).getAsJsonObject();return body.get("device").getAsString().equals(boxName)&&body.get("phase").getAsString().equals(phase)&&body.getAsJsonObject("boombox").get("strap").getAsInt()==0xc82040&&body.getAsJsonObject("boombox").get("title").getAsString().equals("Проверка бумбокса");}),"Real relay carries boombox color and display "+phase);
            }
            String signed=envelope(a,payload("sync","play.neft.games"));check(raw(signed).statusCode()==200,"Signed request accepted");check(raw(signed).statusCode()!=200,"Replay rejected");
            var tampered=JsonParser.parseString(envelope(a,payload("sync","play.neft.games"))).getAsJsonObject();tampered.addProperty("payload",Base64.getEncoder().encodeToString(payload("sync","other.example").toString().getBytes(StandardCharsets.UTF_8)));check(raw(tampered.toString()).statusCode()!=200,"Signature tampering rejected");
            server.destroy();server.waitFor();server=new ProcessBuilder("python3","relay/server.py","--port",String.valueOf(port),"--database",temp.resolve("relay.sqlite3").toString()).redirectErrorStream(true).redirectOutput(temp.resolve("relay-restart.log").toFile()).start();
            for(int i=0;i<100&&(!Files.exists(temp.resolve("relay-restart.log"))||!Files.readString(temp.resolve("relay-restart.log")).contains("Vaporworks relay on"));i++)Thread.sleep(50);
            boolean persisted=false;for(int i=0;i<100;i++){try{persisted=request(b,payload("sync","play.neft.games")).getAsJsonArray("messages").size()==1;break;}catch(java.io.IOException ex){Thread.sleep(50);}}check(persisted,"Messages survive relay restart");
            var channel=payload("group","play.neft.games");channel.addProperty("name","Канал");channel.addProperty("channel",true);var subs=new JsonArray();subs.add(b.account());channel.add("members",subs);var channelResult=request(a,channel);String cid=channelResult.getAsJsonArray("groups").asList().stream().map(JsonElement::getAsJsonObject).filter(g->g.get("name").getAsString().equals("Канал")).findFirst().orElseThrow().get("id").getAsString();
            var post=payload("message","play.neft.games");post.addProperty("target",cid);post.addProperty("body","Channel post");check(raw(envelope(b,post)).statusCode()!=200,"Channel subscriber cannot publish");request(a,post);
            var admin=payload("admin","play.neft.games");admin.addProperty("target",cid);admin.addProperty("member",b.account());admin.addProperty("enabled",true);check(raw(envelope(e,admin)).statusCode()!=200,"Non-owner cannot assign channel admin");request(a,admin);check(raw(envelope(b,post)).statusCode()==200,"Assigned channel admin can publish");admin.addProperty("enabled",false);request(a,admin);check(raw(envelope(b,post)).statusCode()!=200,"Revoked admin cannot publish");
            var ownerLeave=payload("leave","play.neft.games");ownerLeave.addProperty("target",cid);check(raw(envelope(a,ownerLeave)).statusCode()!=200,"Owner cannot abandon channel subscribers");
            var tableCreate=payload("durak","cards.example");tableCreate.addProperty("action","create");tableCreate.addProperty("value",1);
            var table=request(a,tableCreate).getAsJsonObject("durak").getAsJsonObject("game");String tableId=table.get("room").getAsString();
            var tableJoin=payload("durak","cards.example");tableJoin.addProperty("action","join");tableJoin.addProperty("table",tableId);
            check(request(b,tableJoin).getAsJsonObject("durak").getAsJsonObject("game").getAsJsonArray("players").size()==3,"Signed online table has two humans and a bot");
            var tableStart=payload("durak","cards.example");tableStart.addProperty("action","start");
            check(!request(b,tableStart).getAsJsonObject("durak").getAsJsonObject("game").get("started").getAsBoolean(),"Only signed table owner can start");
            check(request(a,tableStart).getAsJsonObject("durak").getAsJsonObject("game").getAsJsonArray("hand").size()==6,"Online game deals private hand");
            check(request(e,payload("sync","cards.example")).getAsJsonObject("durak").get("game").isJsonNull(),"Non-member receives no online game state");
            Identity photoAlice=new Identity(temp.resolve("photo-alice")),photoBob=new Identity(temp.resolve("photo-bob"));
            request(photoAlice,payload("sync","photos.example"));request(photoBob,payload("sync","photos.example"));
            contacts(photoAlice,photoBob,"photos.example");
            var photoImage=new java.awt.image.BufferedImage(160,120,java.awt.image.BufferedImage.TYPE_INT_RGB);var randomPhoto=new Random(7);for(int y=0;y<120;y++)for(int x=0;x<160;x++)photoImage.setRGB(x,y,randomPhoto.nextInt());
            Path photoSource=temp.resolve("photo.png");javax.imageio.ImageIO.write(photoImage,"png",photoSource.toFile());var photoParts=PhotoMessages.encode(photoSource);check(photoParts.size()>1,"HTTP photo uses multiple messages");
            var secondPhotoParts=PhotoMessages.encode(photoSource);
            check(!photoParts.getFirst().equals(secondPhotoParts.getFirst()),"Repeated photo sends have distinct IDs");
            for(var sending:List.of(photoParts,secondPhotoParts))for(int i=0;i<sending.size();i+=20){
                var upload=payload("attachment","photos.example");upload.addProperty("target",photoBob.account());
                var batch=new JsonArray();for(String part:sending.subList(i,Math.min(i+20,sending.size())))batch.add(part);upload.add("parts",batch);
                request(photoAlice,upload);request(photoAlice,upload); // retry must not duplicate a send
            }
            var deliveredPhotos=request(photoBob,payload("sync","photos.example")).getAsJsonArray("messages");
            var decodedPhotos=PhotoMessages.decode(deliveredPhotos,temp.resolve("photo-cache"));
            check(decodedPhotos.size()==2,"Repeated photo reaches recipient twice, while retries are deduplicated");
            var firstImage=javax.imageio.ImageIO.read(temp.resolve("photo-cache").resolve(decodedPhotos.get(0).ref().substring(PhotoMessages.REF.length())+".png").toFile());
            var secondImage=javax.imageio.ImageIO.read(temp.resolve("photo-cache").resolve(decodedPhotos.get(1).ref().substring(PhotoMessages.REF.length())+".png").toFile());
            check(firstImage.getWidth()==secondImage.getWidth()&&firstImage.getHeight()==secondImage.getHeight()&&java.util.Arrays.equals(firstImage.getRGB(0,0,firstImage.getWidth(),firstImage.getHeight(),null,0,firstImage.getWidth()),secondImage.getRGB(0,0,secondImage.getWidth(),secondImage.getHeight(),null,0,secondImage.getWidth())),"Repeated sends retain identical pixels");
            check(PhotoMessages.decode(request(e,payload("sync","photos.example")).getAsJsonArray("messages"),temp.resolve("forbidden-photo-cache")).isEmpty(),"Photo inherits private message access control");
            Identity roundAlice=new Identity(temp.resolve("round-alice")),roundBob=new Identity(temp.resolve("round-bob"));
            request(roundAlice,payload("sync","rounds.example"));request(roundBob,payload("sync","rounds.example"));
            contacts(roundAlice,roundBob,"rounds.example");
            var frames=new ArrayList<java.awt.image.BufferedImage>();
            for(int i=0;i<RoundMessages.COUNT;i++){
                var videoFrame=new java.awt.image.BufferedImage(96,96,java.awt.image.BufferedImage.TYPE_INT_RGB);
                for(int y=0;y<96;y++)for(int x=0;x<96;x++)videoFrame.setRGB(x,y,randomPhoto.nextInt());
                frames.add(videoFrame);
            }
            var clip=RoundMessages.encode(frames);
            var roundParts=PhotoMessages.roundParts(clip);
            check(roundParts.size()>1&&roundParts.size()<=38,"Video is bounded and uses multiple relay messages");
            Collections.reverse(roundParts);
            for(String part:roundParts){
                var upload=payload("message","rounds.example");
                upload.addProperty("target",roundBob.account());
                upload.addProperty("body",part);
                request(roundAlice,upload);
            }
            var receivedAttachments=request(roundBob,payload("sync","rounds.example")).getAsJsonArray("messages");
            var clips=PhotoMessages.decodeRounds(receivedAttachments,temp.resolve("round-cache"));
            check(clips.size()==1&&clips.getFirst().ref().startsWith(RoundMessages.REF),"Signed HTTP relay reconstructs a video from reversed parts");
            Path savedClip=temp.resolve("round-cache").resolve(clips.getFirst().ref().substring(RoundMessages.REF.length())+".jpg");
            check(Arrays.equals(clip,Files.readAllBytes(savedClip)),"Video bytes are unchanged after HTTP transfer");
            check(PhotoMessages.decode(receivedAttachments,temp.resolve("round-as-photo")).isEmpty(),"Video parts do not appear as photos");
            check(PhotoMessages.decodeRounds(request(e,payload("sync","rounds.example")).getAsJsonArray("messages"),temp.resolve("forbidden-round-cache")).isEmpty(),"Video inherits private message access control");
            byte[] audio=new byte[RoundMessages.SECONDS*RoundMessages.AUDIO_RATE];
            new Random(32).nextBytes(audio);
            byte[] voicedClip=RoundMessages.encode(frames,audio);
            byte[] voice=RoundMessages.pack(new byte[0],audio);
            for(byte[] media:List.of(voicedClip,voice)){
                var mediaParts=PhotoMessages.roundParts(media);
                for(int offset=0;offset<mediaParts.size();offset+=20){
                    var upload=payload("attachment","rounds.example");
                    upload.addProperty("target",roundBob.account());
                    var parts=new JsonArray();
                    for(String part:mediaParts.subList(offset,Math.min(offset+20,mediaParts.size())))parts.add(part);
                    upload.add("parts",parts);
                    request(roundAlice,upload);
                }
            }
            var audioMessages=request(roundBob,payload("sync","rounds.example")).getAsJsonArray("messages");
            var audioClips=PhotoMessages.decodeRounds(audioMessages,temp.resolve("audio-cache"));
            check(audioClips.size()==3,"HTTP relay delivers video with sound and voice messages");
            for(var media:audioClips){
                boolean isVoice=media.ref().startsWith(RoundMessages.VOICE_REF);
                if(!isVoice&&!media.ref().startsWith(RoundMessages.REF))continue;
                String id=media.ref().substring((isVoice?RoundMessages.VOICE_REF:RoundMessages.REF).length());
                Path path=temp.resolve("audio-cache").resolve(id+".vwm");
                if(!Files.exists(path))continue;
                var decoded=RoundMessages.unpack(Files.readAllBytes(path));
                check(Arrays.equals(audio,decoded.audio()),"Audio survives relay transfer unchanged");
                check(isVoice==(decoded.atlas().length==0),"Voice and video payloads retain their type");
            }
            for(int i=0;i<receivedAttachments.size();i++){
                if(receivedAttachments.get(i).getAsJsonObject().get("body").getAsString().startsWith(RoundMessages.PREFIX)){
                    receivedAttachments.remove(i);
                    break;
                }
            }
            check(PhotoMessages.decodeRounds(receivedAttachments,temp.resolve("truncated-round-cache")).isEmpty(),"Incomplete video stays hidden");


        }finally{server.destroy();if(!server.waitFor(5,java.util.concurrent.TimeUnit.SECONDS))server.destroyForcibly();}
    }
}
