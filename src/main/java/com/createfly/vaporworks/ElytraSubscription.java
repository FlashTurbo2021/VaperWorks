package com.createfly.vaporworks;

import com.google.gson.reflect.TypeToken;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.LevelResource;
import java.nio.file.*;
import java.io.IOException;
import java.util.*;

/** Real-time player entitlement, saved immediately on purchase in the current world. */
public final class ElytraSubscription {
    public static final long DAY=86_400_000L;
    private static final Map<UUID,Long> EXPIRY=new HashMap<>();
    private static MinecraftServer owner;
    private static Path file;
    public static int price=1000;
    private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger("vaporworks/elytra");
    public static void init() {
        ServerLifecycleEvents.SERVER_STARTING.register(ElytraSubscription::load);
        ServerLifecycleEvents.SERVER_STOPPED.register(s->{EXPIRY.clear();owner=null;file=null;});
    }
    static void load(MinecraftServer server) {
        owner=server;EXPIRY.clear();file=server.getWorldPath(LevelResource.ROOT).resolve("vaporworks-elytra-subscriptions.json");
        PhoneEconomyConfig.load();price=PhoneEconomyConfig.elytraPrice;
        PhoneDiscs.price=PhoneEconomyConfig.discPrice;
        if(Files.exists(file)) try {
            Map<String,Long> saved=PhoneData.JSON.fromJson(Files.readString(file),new TypeToken<Map<String,Long>>(){}.getType());
            if(saved==null)throw new IOException("Empty subscription data");
            for(var entry:saved.entrySet()) EXPIRY.put(UUID.fromString(entry.getKey()),entry.getValue());
        } catch(Exception e) {throw new IllegalStateException("Cannot load elytra subscriptions; preserve and repair "+file,e);}
    }
    private static void persist() throws IOException {
        Path temp=file.resolveSibling(file.getFileName()+".tmp");
        Files.writeString(temp,PhoneData.JSON.toJson(EXPIRY));
        try {Files.move(temp,file,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
        catch(AtomicMoveNotSupportedException e){Files.move(temp,file,StandardCopyOption.REPLACE_EXISTING);}
    }
    public static long expires(Player player) {return player instanceof ServerPlayer p && p.level().getServer()==owner?EXPIRY.getOrDefault(p.getUUID(),0L):0;}
    public static boolean active(Player player) {return expires(player)>System.currentTimeMillis();}
    public static long extend(long old,long now) {return Math.addExact(Math.max(old,now),PhoneEconomyConfig.durationMillis());}
    public static boolean controlAvailable() {
        try {return Class.forName("ru.elytracontrol.SubscriptionBridge").getField("API_VERSION").getInt(null)==1;}
        catch(ReflectiveOperationException | LinkageError e){return false;}
    }
    public static String purchase(ServerPlayer player,long now) {
        if(player.level().getServer()!=owner || file==null)return "Подписки пока недоступны";
        if(!controlAvailable())return "Нужен Elytra Control 1.0.2 на сервере";
        double balance=BuyerEconomy.balance(player.getUUID());
        if(balance<0)return "KPKH Buyer недоступен";
        if(balance<price)return "Недостаточно валюты KPKH Buyer";
        UUID id=player.getUUID();long old=EXPIRY.getOrDefault(id,0L);
        // Persist the entitlement before charging: interruption can never lose a paid day.
        try {EXPIRY.put(id,extend(old,now));persist();}
        catch(IOException | ArithmeticException e){restore(id,old);LOG.error("Cannot persist subscription",e);return "Не удалось сохранить подписку; оплата не списана";}
        try {
            if(!BuyerEconomy.withdraw(id,price)) {
                restore(id,old);persist();return "Оплата не прошла";
            }
        } catch(ReflectiveOperationException | IOException e) {
            // An unknown payment outcome keeps the persisted day, avoiding a paid-but-lost entitlement.
            LOG.error("Subscription payment error for {}",id,e);
            return "Ошибка оплаты; проверьте баланс и срок подписки";
        }
        try {Class.forName("ru.elytracontrol.GliderSuppression").getMethod("updatePlayer",ServerPlayer.class).invoke(null,player);}
        catch(ReflectiveOperationException e){LOG.warn("Flight equipment will update on next tick",e);}
        return "Подписка на элитры продлена на "+PhoneEconomyConfig.elytraMinutes+" мин";
    }
    private static void restore(UUID id,long old){if(old==0)EXPIRY.remove(id);else EXPIRY.put(id,old);}
    private ElytraSubscription() {}
}
