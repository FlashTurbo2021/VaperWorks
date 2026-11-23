package com.createfly.vaporworks.effects;

import com.google.gson.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import java.util.*;

/** Cosmetic empty_vessel events transported by Vapor Works' existing signed relay. */
public final class VisualSync {
    private record Draw(InteractionHand hand, ItemStack stack, String id, long until) {}
    private record Breath(UUID player, int color, float size, int duration, int age) {}
    private static final Map<UUID, Draw> draws = new HashMap<>();
    private static final Map<UUID, Breath> breaths = new HashMap<>();
    private static ClientLevel level;
    private static boolean loaded(String id) {
        return Set.of("charged_vessel", "charged_vessel_c", "charged_vessel_b", "charged_vessel_d").contains(id);
    }
    public static int color(String id) {
        return switch (id) {case "charged_vessel_c" -> 0xD482AD; case "charged_vessel_b" -> 0x71BCE8; case "charged_vessel_d" -> 0xAE82DC; default -> 0x9ABD86;};
    }
    public static float size(String id) { return "charged_vessel_d".equals(id) ? 1.6f : 1.35f; }
    public static void send(String phase, String id, int ticks) {
        if (!VaporworksCompat.available() || id == null || !loaded(id)) return;
        try {
            JsonObject data = new JsonObject();
            data.addProperty("op", "puff"); data.addProperty("phase", phase);
            data.addProperty("device", "vaporfx:" + id); data.addProperty("ticks", ticks);
            com.createfly.vaporworks.clientonly.RelayClient.send(data);
        } catch (LinkageError ignored) {}
    }
    public static void remote(JsonObject event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        try {
            long age = System.currentTimeMillis()/1000 - event.get("at").getAsLong();
            if (age < -1 || age > 5) return;
            JsonObject data = JsonParser.parseString(event.get("body").getAsString()).getAsJsonObject();
            if (!mc.level.dimension().identifier().toString().equals(data.get("dimension").getAsString())) return;
            UUID uuid = UUID.fromString(data.get("uuid").getAsString());
            if (uuid.equals(mc.player.getUUID())) return;
            var p = mc.level.getPlayerByUUID(uuid);
            if (p == null || !p.isAlive() || p.isSpectator() || p.isUnderWater() || p.distanceToSqr(mc.player) > 32*32) return;
            String device = data.get("device").getAsString();
            if (!device.startsWith("vaporfx:")) return;
            String id = device.substring(9);
            if (!loaded(id)) return;
            InteractionHand hand = null;
            for (var h : InteractionHand.values()) {
                String actual = RenamedItems.id(p.getItemInHand(h));
                if (actual != null && (actual.equals("empty_vessel") || loaded(actual))) { hand = h; break; }
            }
            if (hand == null) return;
            if (level != mc.level) clear(mc);
            switch (data.get("phase").getAsString()) {
                case "start" -> {
                    if (draws.size() >= 64 && !draws.containsKey(uuid)) return;
                    draws.put(uuid, new Draw(hand, p.getItemInHand(hand), id, mc.level.getGameTime()+100));
                    start(p, hand);
                }
                case "cancel" -> stop(mc, uuid);
                case "end" -> {
                    stop(mc, uuid);
                    int ticks = data.get("ticks").getAsInt();
                    if (ticks < 24 || ticks > 60 || (breaths.size() >= 64 && !breaths.containsKey(uuid))) return;
                    breaths.put(uuid, new Breath(uuid, color(id), size(id), com.createfly.vaporworks.SmokeDynamics.durationForDraw(ticks), 0));
                }
            }
        } catch (RuntimeException | LinkageError error) { org.slf4j.LoggerFactory.getLogger("vaporfx").debug("Ignored invalid empty_vessel relay event", error); }
    }
    public static String visualId(ItemStack stack, String original) {
        for (var d : draws.values()) if (d.stack == stack) return d.id + "_bubbling";
        return original;
    }
    private static void start(net.minecraft.world.entity.player.Player p, InteractionHand hand) {
        p.startUsingItem(hand);
        var flags = (com.createfly.vaporworks.effects.mixin.LivingUseAccess)p;
        flags.vaporfx$useFlag(1, true);
        flags.vaporfx$useFlag(2, hand == InteractionHand.OFF_HAND);
    }
    private static void finish(net.minecraft.world.entity.player.Player p) {
        p.stopUsingItem();
        var flags = (com.createfly.vaporworks.effects.mixin.LivingUseAccess)p;
        flags.vaporfx$useFlag(1, false);
        flags.vaporfx$useFlag(2, false);
    }
    private static void stop(Minecraft mc, UUID uuid) {
        Draw d = draws.remove(uuid);
        var p = mc.level == null ? null : mc.level.getPlayerByUUID(uuid);
        if (d != null && p != null && p.getUseItem() == d.stack) finish(p);
    }
    private static void clear(Minecraft mc) {
        if (level != null) for (var uuid : draws.keySet()) {
            var p = level.getPlayerByUUID(uuid); if (p != null && p.getUseItem() == draws.get(uuid).stack) finish(p);
        }
        draws.clear(); breaths.clear(); level = mc.level;
    }
    public static void tick(Minecraft mc) {
        if (level != mc.level) clear(mc);
        if (mc.level == null || mc.player == null || mc.isPaused()) return;
        for (var uuid : new ArrayList<>(draws.keySet())) {
            Draw d = draws.get(uuid); var p = mc.level.getPlayerByUUID(uuid);
            if (p == null || !p.isAlive() || p.isUnderWater() || p.isSpectator() || p.getItemInHand(d.hand) != d.stack || mc.level.getGameTime() >= d.until) { stop(mc, uuid); continue; }
            if (!p.isUsingItem()) start(p, d.hand);
            if (mc.level.getGameTime()%12 == 0 && p.distanceToSqr(mc.player) <= 32*32)
                VaporworksCompat.remoteSmoke(mc, p, color(d.id), .75f, false);
        }
        var it = breaths.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next(); Breath b = e.getValue(); var p = mc.level.getPlayerByUUID(b.player);
            if (p == null || !p.isAlive() || p.isUnderWater() || p.isSpectator() || b.age >= b.duration) { it.remove(); continue; }
            if (p.distanceToSqr(mc.player) <= 32*32) VaporworksCompat.remoteSmoke(mc, p, b.color, b.size, true);
            e.setValue(new Breath(b.player,b.color,b.size,b.duration,b.age+1));
        }
    }
    private VisualSync() {}
}
