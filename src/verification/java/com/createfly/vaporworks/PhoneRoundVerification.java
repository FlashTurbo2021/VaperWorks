package com.createfly.vaporworks;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

final class PhoneRoundVerification {
    private static int checks;
    private static void check(boolean ok,String message){checks++;if(!ok)throw new AssertionError(message);}
    private static void rejected(byte[] bytes,String message)throws Exception{boolean bad=false;try{PhoneRoundData.decode(bytes);}catch(IOException e){bad=true;}check(bad,message);}
    @SuppressWarnings("unchecked") private static Map<UUID,?> pending()throws Exception{var f=PhoneRounds.class.getDeclaredField("transfers");f.setAccessible(true);return (Map<UUID,?>)f.get(null);}
    private static UUID id(ServerPlayer p)throws Exception{var t=pending().get(p.getUUID());var f=t.getClass().getDeclaredField("id");f.setAccessible(true);return (UUID)f.get(t);}
    private static UUID feed(ServerPlayer p,String target,byte[] bytes)throws Exception{
        PhoneRounds.clear();PhoneRounds.handle(p,new PhonePayload.Round("start",UUID.randomUUID(),target,bytes.length,new byte[0]));check(pending().containsKey(p.getUUID()),"Round upload allocated");UUID id=id(p);
        var server=p.level().getServer();server.getPlayerList().getPlayersByUUID().put(p.getUUID(),p);
        for(int offset=0;offset<bytes.length;offset+=24576){PhoneRounds.handle(p,new PhonePayload.Round("chunk",id,"",offset,Arrays.copyOfRange(bytes,offset,Math.min(bytes.length,offset+24576))));for(int tick=0;tick<200&&!PhoneTransfers.label(p.getUUID()).isEmpty();tick++)PhoneTransfers.tick(server);}server.getPlayerList().getPlayersByUUID().remove(p.getUUID());return id;
    }
    private static void await(MinecraftServer server,ServerPlayer p)throws Exception{long until=System.nanoTime()+10_000_000_000L;var map=pending();server.managedBlock(()->!map.containsKey(p.getUUID())||System.nanoTime()>until);check(!map.containsKey(p.getUUID()),"Round validation completes");}
    static int run(MinecraftServer server)throws Exception{
        var image=new java.awt.image.BufferedImage(256,256,java.awt.image.BufferedImage.TYPE_INT_RGB);var out=new ByteArrayOutputStream();javax.imageio.ImageIO.write(image,"jpg",out);byte[] jpeg=out.toByteArray();
        var media=new PhoneRoundData(1000,List.of(new PhoneRoundData.Frame(0,jpeg),new PhoneRoundData.Frame(900,jpeg)),List.of(new PhoneRoundData.Frame(0,new byte[]{(byte)0xf8,(byte)0xff,(byte)0xfe})));
        byte[] bytes=media.encode();var decoded=PhoneRoundData.decode(bytes);PhoneRoundData.validateImages(decoded);check(decoded.duration()==1000&&decoded.video().size()==2&&decoded.audio().size()==1,"Video/audio timeline round trip");
        rejected(Arrays.copyOf(bytes,bytes.length-1),"Truncated recording rejected");byte[] extra=Arrays.copyOf(bytes,bytes.length+1);rejected(extra,"Trailing data rejected");
        for(int duration:new int[]{0,99,30001,Integer.MAX_VALUE})rejected(new PhoneRoundData(duration,media.video(),media.audio()).encode(),"Duration bounds");
        rejected(new PhoneRoundData(1000,List.of(),media.audio()).encode(),"Video required");rejected(new PhoneRoundData(1000,media.video(),List.of()).encode(),"Audio required");
        rejected(new PhoneRoundData(1000,List.of(new PhoneRoundData.Frame(100,jpeg),new PhoneRoundData.Frame(50,jpeg)),media.audio()).encode(),"Reversed timestamps rejected");
        rejected(new PhoneRoundData(1000,List.of(new PhoneRoundData.Frame(1001,jpeg)),media.audio()).encode(),"Future timestamp rejected");
        rejected(new PhoneRoundData(1000,Collections.nCopies(301,new PhoneRoundData.Frame(0,jpeg)),media.audio()).encode(),"Video count bounded");
        rejected(new PhoneRoundData(1000,media.video(),List.of(new PhoneRoundData.Frame(0,new byte[4097]))).encode(),"Opus packet size bounded");
        boolean invalid=false;try{PhoneRoundData.validateImages(new PhoneRoundData(1000,List.of(new PhoneRoundData.Frame(0,new byte[]{1,2,3})),media.audio()));}catch(IOException e){invalid=true;}check(invalid,"Invalid JPEG rejected");
        var a=PhoneChatVerification.player(server,"RoundAlice");var b=PhoneChatVerification.player(server,"RoundBob");var outsider=PhoneChatVerification.player(server,"RoundOutsider");String target=b.getUUID().toString();
        UUID ref=feed(a,target,bytes);await(server,a);check(PhoneRounds.owns(a,ref)&&PhoneRounds.owns(b,ref)&&!PhoneRounds.owns(outsider,ref),"Offline sender/recipient media ACL");
        Path file=PhoneComms.directory(server).resolve("rounds").resolve(ref+".vwr");check(Arrays.equals(bytes,Files.readAllBytes(file)),"Exact media persisted in world storage");
        PhoneRounds.handle(a,new PhonePayload.Round("get",ref,"",0,new byte[0]));check(pending().containsKey(a.getUUID()),"Own upload can be downloaded immediately without upload cooldown");PhoneRounds.cancel(a.getUUID());
        int count=PhoneService.accounts(a).get(a.getUUID().toString()).messages().size();PhoneRounds.handle(a,new PhonePayload.Round("chunk",ref,"",0,bytes));check(PhoneService.accounts(a).get(a.getUUID().toString()).messages().size()==count,"Duplicate completion cannot duplicate message");
        PhoneRounds.clear();PhoneRounds.handle(outsider,new PhonePayload.Round("get",ref,"",0,new byte[0]));check(!pending().containsKey(outsider.getUUID()),"Guessed media UUID denied");
        PhoneRounds.clear();PhoneRounds.handle(a,new PhonePayload.Round("start",UUID.randomUUID(),target,PhoneRoundData.MAX_SIZE+1,new byte[0]));check(!pending().containsKey(a.getUUID()),"Oversized allocation denied");
        UUID bad=feed(a,target,new byte[]{1,2,3});await(server,a);check(!PhoneRounds.owns(a,bad),"Malformed media never becomes message");
        PhoneRounds.clear();PhoneRounds.handle(a,new PhonePayload.Round("start",UUID.randomUUID(),target,100,new byte[0]));UUID offset=id(a);PhoneRounds.handle(a,new PhonePayload.Round("chunk",offset,"",1,new byte[]{1}));check(!pending().containsKey(a.getUUID()),"Out of order chunks abort");
        PhoneRounds.clear();PhoneRounds.handle(a,new PhonePayload.Round("start",UUID.randomUUID(),target,100,new byte[0]));PhoneService.handle(a,new PhonePayload.Action("close","","",0));check(!pending().containsKey(a.getUUID()),"Closing phone cancels upload");PhoneService.open(a);
        PhoneChat.create(a,"Round group",target);String group=PhoneChat.contacts(a).getFirst().id();PhoneChat.clear();UUID groupRef=feed(a,group,bytes);await(server,a);check(PhoneRounds.owns(b,groupRef)&&!PhoneRounds.owns(outsider,groupRef),"Group offline delivery and ACL");
        var account=PhoneService.accounts(b).get(target);var saved=PhoneData.ACCOUNT_CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE,account).getOrThrow();check(PhoneData.ACCOUNT_CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE,saved).getOrThrow().messages().stream().anyMatch(m->m.mediaKind().equals("round")&&m.ref().equals(groupRef.toString())),"Circle reference persists through account codec");
        var buf=new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(),server.registryAccess());try{var packet=new PhonePayload.Round("chunk",ref,"",100,new byte[24576]);PhonePayload.Round.CODEC.encode(buf,packet);var round=PhonePayload.Round.CODEC.decode(buf);check(round.id().equals(ref)&&round.value()==100&&round.bytes().length==24576,"Maximum chunk network codec");}finally{buf.release();}
        Files.deleteIfExists(file);Files.deleteIfExists(PhoneComms.directory(server).resolve("rounds").resolve(groupRef+".vwr"));PhoneRounds.clear();return checks;
    }
}
