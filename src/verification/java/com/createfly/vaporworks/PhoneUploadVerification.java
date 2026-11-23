package com.createfly.vaporworks;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import io.netty.buffer.Unpooled;
import java.nio.file.*;
import java.util.*;

/** Real upload handlers, actual decoder, and Buyer SQLite transaction. */
final class PhoneUploadVerification {
    private static int checks;
    private static void check(boolean valid,String description){if(!valid)throw new AssertionError(description);checks++;}
    @SuppressWarnings("unchecked") private static Map<UUID,?> pending() throws Exception {var f=PhoneDiscUploads.class.getDeclaredField("uploads");f.setAccessible(true);return (Map<UUID,?>)f.get(null);}
    @SuppressWarnings("unchecked") private static void resetCooldown() throws Exception {var f=PhoneDiscUploads.class.getDeclaredField("cooldown");f.setAccessible(true);((Map<UUID,Long>)f.get(null)).clear();}
    private static void await(MinecraftServer server,ServerPlayer p) throws Exception {
        var map=pending();long until=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(30);
        server.managedBlock(()->!map.containsKey(p.getUUID())||System.nanoTime()>until);
        check(!map.containsKey(p.getUUID()),"Upload worker completes on the server thread");
    }
    private static UUID feed(ServerPlayer p,byte[] bytes,String ext) throws Exception {
        resetCooldown();UUID id=UUID.randomUUID();
        PhoneDiscUploads.start(p,new PhonePayload.DiscStart(id,2,"Uploaded "+ext,ext,bytes.length));
        check(pending().containsKey(p.getUUID()),"Valid upload starts");
        for(int offset=0;offset<bytes.length;offset+=PhoneDiscUploads.CHUNK)PhoneDiscUploads.chunk(p,new PhonePayload.DiscChunk(id,offset,Arrays.copyOfRange(bytes,offset,Math.min(bytes.length,offset+PhoneDiscUploads.CHUNK))));
        return id;
    }
    static int run(MinecraftServer server,ServerPlayer p,Class<?> economy) throws Exception {
        var recording=Class.forName("space.subkek.customdiscs.fabric.PhoneRecording");
        var disc=Class.forName("space.subkek.customdiscs.fabric.DiscData");var read=disc.getMethod("read",ItemStack.class);
        economy.getMethod("setBalance",UUID.class,double.class).invoke(null,p.getUUID(),1600.0);
        int coins=PhoneService.accounts(p).get(p.getUUID().toString()).coins();
        int price=PhoneDiscs.price;
        var buffer=new RegistryFriendlyByteBuf(Unpooled.buffer(),server.registryAccess());
        try {
            var start=new PhonePayload.DiscStart(UUID.randomUUID(),2,"Песня","mp3",100);
            PhonePayload.DiscStart.CODEC.encode(buffer,start);check(PhonePayload.DiscStart.CODEC.decode(buffer).equals(start),"Upload header codec");buffer.clear();
            var chunk=new PhonePayload.DiscChunk(start.id(),3,new byte[PhoneDiscUploads.CHUNK]);PhonePayload.DiscChunk.CODEC.encode(buffer,chunk);var decoded=PhonePayload.DiscChunk.CODEC.decode(buffer);
            check(decoded.id().equals(chunk.id())&&decoded.offset()==3&&Arrays.equals(decoded.bytes(),chunk.bytes()),"Maximum chunk codec");buffer.clear();
            buffer.writeUUID(start.id());buffer.writeVarInt(0);buffer.writeByteArray(new byte[PhoneDiscUploads.CHUNK+1]);
            boolean rejected=false;try{PhonePayload.DiscChunk.CODEC.decode(buffer);}catch(RuntimeException expected){rejected=true;}
            check(rejected,"Oversized chunk rejected during network decoding");
        }finally{buffer.release();}
        p.getInventory().setItem(2,new ItemStack(Items.MUSIC_DISC_CAT));
        resetCooldown();PhoneDiscUploads.start(p,new PhonePayload.DiscStart(UUID.randomUUID(),2,"Large","mp3",PhoneDiscUploads.MAX_SIZE+1));
        check(!pending().containsKey(p.getUUID())&&BuyerEconomy.balance(p.getUUID())==1600,"Oversized upload never starts or charges");
        resetCooldown();UUID wrong=UUID.randomUUID();PhoneDiscUploads.start(p,new PhonePayload.DiscStart(wrong,2,"Offsets","mp3",100));
        PhoneDiscUploads.chunk(p,new PhonePayload.DiscChunk(wrong,50,new byte[10]));check(!pending().containsKey(p.getUUID()),"Out of order upload cancelled");
        feed(p,"Not audio at all".getBytes(java.nio.charset.StandardCharsets.UTF_8),"mp3");await(server,p);
        check(read.invoke(null,p.getInventory().getItem(2))==null&&BuyerEconomy.balance(p.getUUID())==1600,"Invalid audio leaves disc and money unchanged");
        for(String extension:List.of("mp3","ogg")) {
            byte[] audio=Files.readAllBytes(Path.of("audio-fixtures/test."+extension));
            UUID id=feed(p,audio,extension);await(server,p);
            Object data=read.invoke(null,p.getInventory().getItem(2));
            check(data!=null&&(boolean)disc.getMethod("local").invoke(data),"Uploaded "+extension+" becomes local recorded disc");
            String source=(String)disc.getMethod("source").invoke(data);
            check(Files.isRegularFile(Path.of((String)disc.getMethod("identifier").invoke(data))),"Uploaded audio remains on server");
            double balance=BuyerEconomy.balance(p.getUUID());check(balance==1600-price,"Upload charged exactly one recording");
            PhoneDiscUploads.chunk(p,new PhonePayload.DiscChunk(id,0,new byte[]{1}));check(BuyerEconomy.balance(p.getUUID())==balance,"Duplicate upload chunk cannot charge twice");
            recording.getMethod("discardAudio",String.class).invoke(null,source);p.getInventory().setItem(2,new ItemStack(Items.MUSIC_DISC_CAT));
            economy.getMethod("setBalance",UUID.class,double.class).invoke(null,p.getUUID(),1600.0);
        }
        byte[] audio=Files.readAllBytes(Path.of("audio-fixtures/test.mp3"));
        feed(p,audio,"mp3");p.getInventory().setItem(2,new ItemStack(Items.STONE));await(server,p);
        check(p.getInventory().getItem(2).is(Items.STONE)&&BuyerEconomy.balance(p.getUUID())==1600,"Disc swap during decode aborts without payment");
        p.getInventory().setItem(2,new ItemStack(Items.MUSIC_DISC_CAT));feed(p,audio,"mp3");
        economy.getMethod("setBalance",UUID.class,double.class).invoke(null,p.getUUID(),0.0);await(server,p);
        check(read.invoke(null,p.getInventory().getItem(2))==null&&BuyerEconomy.balance(p.getUUID())==0,"Balance checked again after decoding");
        economy.getMethod("setBalance",UUID.class,double.class).invoke(null,p.getUUID(),1600.0);
        feed(p,audio,"mp3");PhoneService.handle(p,new PhonePayload.Action("close","","",0));
        check(!pending().containsKey(p.getUUID())&&read.invoke(null,p.getInventory().getItem(2))==null&&BuyerEconomy.balance(p.getUUID())==1600,"Closing phone cancels without payment");
        check(PhoneService.accounts(p).get(p.getUUID().toString()).coins()==coins,"File uploads never spend casino coins");
        PhoneService.open(p);PhoneDiscUploads.clear();return checks;
    }
}
