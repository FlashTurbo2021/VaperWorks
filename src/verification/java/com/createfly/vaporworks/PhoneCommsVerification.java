package com.createfly.vaporworks;

import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import java.util.*;
import java.nio.file.*;

final class PhoneCommsVerification {
    private static int checks;
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);checks++;}
    private static class Voice implements PhoneVoice.Backend {
        Set<UUID> online=new HashSet<>();Map<UUID,UUID> routes=new HashMap<>();Set<UUID> recording=new HashSet<>();int played;
        public boolean connected(UUID id){return online.contains(id);}
        public void route(UUID from,UUID to){routes.put(from,to);}
        public void stop(UUID id){routes.remove(id);recording.remove(id);}
        public void record(UUID id){recording.add(id);}
        public byte[][] finish(UUID id){recording.remove(id);return new byte[][]{{1,2,3},new byte[0],{4}};}
        public void play(UUID id,byte[][] frames){played++;}
        public void clear(){routes.clear();recording.clear();}
    }
    private static ServerPlayer player(MinecraftServer server,String name){
        var p=new ServerPlayer(server,server.overworld(),new GameProfile(UUID.randomUUID(),name),ClientInformation.createDefault());
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Vaporworks.BIG_SAMSUNG_PHONE));
        ((PhoneItem)Vaporworks.BIG_SAMSUNG_PHONE).setStoredEnergy(p.getMainHandItem(),PhoneItem.CAPACITY);PhoneService.open(p);return p;
    }
    static int run(MinecraftServer server)throws Exception {
        var alice=player(server,"CommsAlice");var bob=player(server,"CommsBob");var eve=player(server,"CommsEve");
        UUID a=alice.getUUID(),b=bob.getUUID();String target=b.toString();long now=System.currentTimeMillis();
        var real=PhoneVoice.backend;var voice=new Voice();PhoneVoice.backend=voice;voice.online.add(a);voice.online.add(b);
        try {
            check(PhoneComms.state(alice,"").phase().equals("idle"),"Initially no call");
            var buffer=new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(),server.registryAccess());
            try{var packet=new PhonePayload.Comms(PhoneComms.state(alice,"Тест"));PhonePayload.Comms.CODEC.encode(buffer,packet);check(PhonePayload.Comms.CODEC.decode(buffer).equals(packet),"Call state network round trip");}finally{buffer.release();}
            PhoneComms.handle(alice,new PhonePayload.Action("dial",target,"",0),now);
            check(PhoneComms.state(alice,"").phase().equals("idle"),"Offline recipient cannot be called");
            server.getPlayerList().getPlayersByUUID().put(a,alice);server.getPlayerList().getPlayersByUUID().put(b,bob);
            PhoneComms.handle(alice,new PhonePayload.Action("dial",target,"",0),now+6000);
            check(PhoneComms.state(alice,"").phase().equals("outgoing"),"Caller gets outgoing state");
            check(PhoneComms.state(bob,"").phase().equals("incoming"),"Callee gets incoming state");
            PhoneComms.handle(alice,new PhonePayload.Action("accept","","",0),now+6200);
            check(voice.routes.isEmpty(),"Caller cannot accept own call");
            PhoneComms.handle(bob,new PhonePayload.Action("accept","","",0),now+6400);
            check(voice.routes.get(a).equals(b)&&voice.routes.get(b).equals(a),"Accepted call routes in both directions only");
            check(PhoneComms.state(alice,"").phase().equals("active"),"Active call state");
            PhoneComms.handle(alice,new PhonePayload.Action("record",target,"",0),now+6600);
            check(voice.recording.isEmpty(),"Cannot record during live call");
            PhoneComms.disconnect(server,b);
            check(voice.routes.isEmpty()&&PhoneComms.state(alice,"").phase().equals("idle"),"Disconnect ends both directions");
            server.getPlayerList().getPlayersByUUID().remove(b);
            PhoneComms.handle(alice,new PhonePayload.Action("record",target,"",0),now+8000);
            check(voice.recording.contains(a),"Voice note to an offline contact records");
            PhoneComms.handle(alice,new PhonePayload.Action("recordstop","","",0),now+9000);
            check(!PhoneTransfers.label(a).isEmpty(),"Voice upload waits for cellular transfer");PhoneTransfers.tick(server);
            var messages=PhoneService.accounts(bob).get(target).messages();
            var note=messages.getLast();check(note.mediaKind().equals("voice")&&note.duration()==1,"Offline voice metadata persisted");
            check(Arrays.deepEquals(PhoneComms.read(server,note.ref()),new byte[][]{{1,2,3},new byte[0],{4}}),"Voice frame file round trip including pause");
            PhoneComms.handle(eve,new PhonePayload.Action("playvoice","",note.ref(),0),now+9500);
            check(voice.played==0,"Unrelated account cannot play a guessed voice UUID");
            server.getPlayerList().getPlayersByUUID().put(b,bob);
            PhoneComms.handle(bob,new PhonePayload.Action("playvoice","",note.ref(),0),now+9700);
            check(voice.played==0,"Playback waits for cellular download");PhoneTransfers.tick(server);
            check(voice.played==1,"Recipient can play own voice attachment after download");
            Files.deleteIfExists(PhoneComms.directory(server).resolve(note.ref()+".opusframes"));
            PhoneComms.handle(alice,new PhonePayload.Action("record",target,"",0),now+10000);
            PhoneComms.handle(alice,new PhonePayload.Action("recordcancel","","",0),now+11000);
            check(!voice.recording.contains(a)&&PhoneService.accounts(bob).get(target).messages().size()==1,"Cancel discards recording without sending");
            long savedBefore;try(var files=Files.list(PhoneComms.directory(server))){savedBefore=files.filter(f->f.toString().endsWith(".opusframes")).count();}
            PhoneComms.handle(alice,new PhonePayload.Action("record",target,"",0),now+12000);
            PhoneComms.handle(alice,new PhonePayload.Action("recordstop","","",0),now+12100);
            check(!PhoneTransfers.label(a).isEmpty(),"Recorded voice waits in memory until upload completes");
            PhoneTransfers.cancel(a);PhoneTransfers.tick(server);
            try(var files=Files.list(PhoneComms.directory(server))){check(files.filter(f->f.toString().endsWith(".opusframes")).count()==savedBefore,"Cancelled voice upload leaves no orphaned disk file");}
            PhoneComms.handle(alice,new PhonePayload.Action("record",target,"",0),now+13000);
            PhoneTransfers.queue(alice,"Занято",100000,()->{});
            PhoneComms.handle(alice,new PhonePayload.Action("recordstop","","",0),now+13100);
            try(var files=Files.list(PhoneComms.directory(server))){check(files.filter(f->f.toString().endsWith(".opusframes")).count()==savedBefore,"Busy queue cannot leak an unreferenced recording file");}
            PhoneTransfers.cancel(a);
            boolean invalid=false;try{PhoneComms.read(server,"../bad");}catch(IllegalArgumentException expected){invalid=true;}check(invalid,"Voice path traversal rejected");
            invalid=false;try{PhoneComms.write(server,UUID.randomUUID().toString(),new byte[1501][]);}catch(java.io.IOException expected){invalid=true;}check(invalid,"Oversized frame count rejected");
            var legacy=PhoneData.ACCOUNT_CODEC.parse(JsonOps.INSTANCE,PhoneData.JSON.fromJson("\"{\\\"name\\\":\\\"Old\\\",\\\"coins\\\":5,\\\"daily\\\":0,\\\"messages\\\":[{\\\"from\\\":\\\"a\\\",\\\"fromName\\\":\\\"A\\\",\\\"to\\\":\\\"b\\\",\\\"toName\\\":\\\"B\\\",\\\"body\\\":\\\"hello\\\",\\\"time\\\":0}]}\"",com.google.gson.JsonElement.class)).getOrThrow();
            check(legacy.messages().getFirst().mediaKind().equals("text"),"Old world text records remain readable");
            if(net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("camerapture")){
                UUID photo=UUID.randomUUID();var stack=me.chrr.camerapture.item.PictureItem.create("Tester",photo);alice.getInventory().setItem(4,stack);
                check(photo.equals(PhonePhotos.picture(stack)),"Reads real Camerapture component");
                PhoneService.handle(alice,new PhonePayload.Action("photo",target,"",4),now+20000);
                check(PhoneService.accounts(bob).get(target).messages().getLast().ref().equals(photo.toString()),"Photo UUID delivered offline");
                check(alice.getInventory().getItem(4)==stack&&stack.getCount()==1,"Photo stays in sender inventory unchanged");
                check(bob.getInventory().countItem(stack.getItem())==0,"Receiver does not get duplicate picture item");
                int count=PhoneService.accounts(bob).get(target).messages().size();
                PhoneService.handle(alice,new PhonePayload.Action("photo",target,photo.toString(),-1),now+22000);
                check(PhoneService.accounts(bob).get(target).messages().size()==count,"Client cannot forge photo by reference or invalid slot");
            }
        }finally{
            PhoneComms.clear();PhoneTransfers.clear();PhoneVoice.backend=real;
            server.getPlayerList().getPlayersByUUID().remove(a);server.getPlayerList().getPlayersByUUID().remove(b);
        }
        return checks;
    }
}
