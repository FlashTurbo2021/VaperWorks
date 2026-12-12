package com.createfly.vaporworks.clientonly;

import com.createfly.vaporworks.client.PhoneCallView;
import com.createfly.vaporworks.client.PhoneHandMode;
import com.createfly.vaporworks.client.PhoneHandset;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.UUID;

/** Short-lived cosmetic updates, carried by the relay's existing room events. */
public final class HandsetPresence {
    private static final String PREFIX = "vaporworks:handset/";
    private static final long LIFETIME = 7_000_000_000L;
    private static final long REFRESH = 2_500_000_000L;
    private static final HashMap<UUID, Seen> REMOTE = new HashMap<>();
    private static Object world;
    private static String room = "", dimension = "", sent = "";
    private static long next;
    private record Seen(PhoneHandset handset, boolean front, boolean unfolded, long expires) {}

    private HandsetPresence() {}

    private static void reset(Minecraft mc) {
        String current = mc.level == null ? "" : mc.level.dimension().identifier().toString();
        if (world == mc.level && room.equals(RelayClient.room) && dimension.equals(current)) return;
        world = mc.level;
        room = RelayClient.room;
        dimension = current;
        sent = "";
        next = 0;
        REMOTE.clear();
    }

    static JsonObject sample(Minecraft mc) {
        reset(mc);
        if (mc.player == null || mc.getSingleplayerServer() != null && !mc.getSingleplayerServer().isPublished()) return null;
        long now = System.nanoTime();
        REMOTE.values().removeIf(seen -> now >= seen.expires());
        String code = "";
        if (PhoneCallView.localHolding(mc)) {
            var handset = PhoneCallView.handset(mc.player);
            code = handset.model().substring("handset_".length()) + '/' + paint(handset.color()) + '/'
                    + paint(handset.caseColor()) + '/' + (PhoneCallView.localFrontCamera() ? '1' : '0')
                    + (PhoneHandMode.unfolded() ? '1' : '0');
        }
        if (code.equals(sent) && (code.isEmpty() || now < next)) return null;
        sent = code;
        next = now + REFRESH;
        var packet = new JsonObject();
        packet.addProperty("op", "puff");
        packet.addProperty("phase", "bind");
        packet.addProperty("device", PREFIX + (code.isEmpty() ? "off" : code));
        return packet;
    }

    private static String paint(Integer color) {
        return color == null ? "-" : Integer.toHexString(color & 0xffffff);
    }

    static boolean receive(JsonObject event) {
        try {
            var data = JsonParser.parseString(event.get("body").getAsString()).getAsJsonObject();
            String named = data.has("device") ? data.get("device").getAsString() : "";
            if (!named.startsWith(PREFIX)) return false;
            var mc = Minecraft.getInstance();
            reset(mc);
            if (mc.player == null || mc.level == null || !dimension.equals(data.get("dimension").getAsString())
                    || System.currentTimeMillis() / 1000 - event.get("at").getAsLong() > 5) return true;
            UUID id = UUID.fromString(data.get("uuid").getAsString());
            var player = mc.level.getPlayerByUUID(id);
            if (player == null || player == mc.player) return true;
            String value = named.substring(PREFIX.length());
            if (value.equals("off")) REMOTE.remove(id);
            else if (value.matches("0(?:0[1-9]|1[0-4])/(?:-|[0-9a-f]{1,6})/(?:-|[0-9a-f]{1,6})/[01]{2}")) {
                String[] parts = value.split("/");
                var model = new PhoneHandset("handset_" + parts[0], color(parts[1]), color(parts[2]));
                REMOTE.put(id, new Seen(model, parts[3].charAt(0) == '1', parts[3].charAt(1) == '1',
                        System.nanoTime() + LIFETIME));
            }
            return true;
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private static Integer color(String value) { return value.equals("-") ? null : Integer.parseInt(value, 16); }

    private static Seen seen(Player player) {
        reset(Minecraft.getInstance());
        var seen = REMOTE.get(player.getUUID());
        return seen != null && System.nanoTime() < seen.expires() ? seen : null;
    }

    public static PhoneHandset handset(Player player) {
        var seen = seen(player);
        return seen == null ? null : seen.handset();
    }

    public static boolean front(Player player) {
        var seen = seen(player);
        return seen != null && seen.front();
    }

    public static boolean unfolded(Player player) {
        var seen = seen(player);
        return seen != null && seen.unfolded();
    }
}
