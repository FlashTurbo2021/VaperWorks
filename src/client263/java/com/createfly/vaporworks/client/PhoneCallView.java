package com.createfly.vaporworks.client;

import com.createfly.vaporworks.clientonly.ClientMod;
import com.createfly.vaporworks.clientonly.CallHandsetVisual;
import com.createfly.vaporworks.clientonly.HandsetPresence;
import com.createfly.vaporworks.clientonly.VoiceBridgeCalls;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.core.BlockPos;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Presentation for the active call, independent of the actual hand slots. */
public final class PhoneCallView {
    private static final CallWorldCamera CAMERA = new CallWorldCamera();
    private static KeyMapping openCall;
    private static long started;
    private static String sceneCall = "", receivedPayload = "", sentPayload = "";
    private static CallSceneFrame remoteFrame;
    private static java.util.UUID cameraPeer;
    private static BlockPos streamOrigin;
    private static Player nearbySubject;
    private static Object nearbyLevel;
    private static int nearbyStableTicks;
    private static Object streamLevel;
    private static long streamId, nextScene;
    private static final long SCENE_INTERVAL = 320_000_000L;

    public static void registerKey() {
        PhoneHandMode.registerKey();
        openCall = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.vaporworks.call_screen",
                InputConstants.KEY_F7, KeyMapping.Category.MULTIPLAYER));
    }

    private static boolean inCall(Minecraft mc) {
        return mc.player != null && !mc.player.isSpectator() && mc.player.isAlive()
                && !PhoneClient.comms.state.phase().equals("idle");
    }

    public static boolean localHolding(Minecraft mc) {
        return mc.player != null && !mc.player.isSpectator() && mc.player.isAlive()
                && (inCall(mc) || PhoneWorldPhoto.active() || PhoneHandMode.raised());
    }

    public static boolean localFrontCamera() {
        return PhoneWorldPhoto.active() ? PhoneWorldPhoto.selfieActive() : VoiceBridgeCalls.localCamera();
    }

    public static boolean holdingHandset(Player player) {
        Minecraft mc = Minecraft.getInstance();
        if (player == mc.player) return localHolding(mc);
        return player != null && (HandsetPresence.handset(player) != null
                || inCall(mc) && player.getUUID().equals(VoiceBridgeCalls.videoPeer()));
    }

    public static PhoneHandset handset(Player player) {
        if (player == Minecraft.getInstance().player) {
            var selected = PhoneWorldPhoto.active() ? null : VoiceBridgeCalls.localHandset();
            return selected != null ? selected : PhoneHandset.local();
        }
        var visible = HandsetPresence.handset(player);
        if (visible != null) return visible;
        if (player.getUUID().equals(VoiceBridgeCalls.videoPeer()) && VoiceBridgeCalls.peerHandset() != null)
            return VoiceBridgeCalls.peerHandset();
        var stack = player.getMainHandItem();
        if (!PhoneHandMode.smartphone(stack)) stack = player.getOffhandItem();
        return PhoneHandset.from(stack, false);
    }

    public static boolean inHand() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && !mc.player.isSpectator() && mc.player.isAlive()
                && (((inCall(mc) || PhoneHandMode.raised()) && !(mc.gui.screen() instanceof PhoneScreen))
                    || PhoneHandDisplay.active() || PhoneWorldPhoto.active())
                && mc.options.getCameraType().isFirstPerson()
                && !mc.gui.hud.isHidden() && !mc.player.isScoping();
    }

    private static boolean worldScreen(Minecraft mc) {
        return mc.gui.screen() == null || mc.gui.screen() instanceof ChatScreen || mc.gui.screen() instanceof PauseScreen;
    }

    private static net.minecraft.world.entity.LivingEntity.SwingDescription lastSwing;
    private static int swingSequence;
    private static net.minecraft.world.entity.LivingEntity.SwingDescription latestSwing;

    private static long latestSwingAt;

    static net.minecraft.world.entity.LivingEntity.SwingDescription latestSwing() {
        return System.nanoTime() - latestSwingAt < 1_000_000_000L ? latestSwing : null;
    }

    static int swingSequence(Player player) {
        trackSwing(player);
        return swingSequence;
    }

    private static void trackSwing(Player player) {
        var swing = player.getCurrentSwing();
        if (swing != lastSwing) {
            lastSwing = swing;
            if (swing != null) {
                swingSequence++;
                latestSwing = swing;
                latestSwingAt = System.nanoTime();
            }
        }
    }

    public static void tick(Minecraft mc) {
        PhoneHandMode.tick(mc);
        Player candidate = visibleSubject(mc);
        if (candidate == null || candidate != nearbySubject || mc.level != nearbyLevel) {
            nearbySubject = candidate;
            nearbyLevel = mc.level;
            nearbyStableTicks = 0;
        } else if (nearbyStableTicks < 6) {
            nearbyStableTicks++;
        }
        if (!inCall(mc)) {
            lastSwing = latestSwing = null;
            started = 0;
            cameraPeer = null;
            CAMERA.close();
            resetScene("");
        } else {
            if (VoiceBridgeCalls.localCamera() && mc.player != null) trackSwing(mc.player);
            if (!VoiceBridgeCalls.peerCamera() && (cameraPeer != null || remoteFrame != null)) {
                cameraPeer = null;
                remoteFrame = null;
                receivedPayload = "";
                CAMERA.close();
            }
            if (PhoneClient.comms.state.phase().equals("active")) {
                if (started == 0) started = System.nanoTime();
            } else {
                started = 0;
            }
            if (openCall.consumeClick() && !(mc.gui.screen() instanceof PauseScreen) && worldScreen(mc)) PhoneClient.openCall();
        }
        while (openCall.consumeClick()) {
            // Discard key repeats and presses made outside a call.
        }
    }

    static boolean matchesOpenKey(net.minecraft.client.input.KeyEvent event) {
        return openCall != null && openCall.matches(event);
    }

    static void minimize() {
        while (openCall.consumeClick()) {
            // Closing the GUI can expose a queued press from the same key.
        }
        Minecraft.getInstance().gui.setScreen(null);
    }

    public static boolean phoneGui() {
        var mc = Minecraft.getInstance();
        return inCall(mc) && mc.gui.screen() instanceof PhoneScreen;
    }

    public static boolean hideHeldItem(net.minecraft.world.InteractionHand hand, ItemStack stack) {
        return inHand() && (hand == net.minecraft.world.InteractionHand.OFF_HAND || isPhoneItem(stack));
    }

    public static boolean isPhoneItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        var device = ClientMod.device(stack);
        return (device != null && device.model().kind().equals("phone"))
                || LandlineControls.kind(stack) == LandlineControls.Kind.CELLPHONE;
    }

    /** Updates the texture binding before the first-person hand pass. */
    public static void bindHandsetDisplay() {
        var apps = PhoneHandDisplay.frame();
        if (apps != null || PhoneHandDisplay.active()) { CallScreenTexture.bind(apps); return; }
        var photo = PhoneWorldPhoto.handsetFrame();
        CallScreenTexture.bind(PhoneWorldPhoto.active() ? photo : screenReady() ? CAMERA.renderTarget() : null);
    }

    public static void captureCamera() {
        Minecraft mc = Minecraft.getInstance();
        if (PhoneWorldPhoto.active() || !(inHand() || phoneGui()) || !VoiceBridgeCalls.peerCamera()) return;
        var peer = VoiceBridgeCalls.videoPeer();
        if (!java.util.Objects.equals(cameraPeer, peer)) {
            CAMERA.close();
            cameraPeer = peer;
        }
        var phone = mc.gui.screen() instanceof PhoneScreen screen ? screen : null;
        CAMERA.callAspect(phone != null ? phone.callAspect()
                : CallHandsetVisual.callAspect(handset(mc.player).model(), PhoneHandMode.unfolded()));
        Player subject = nearbyStableTicks >= 6 ? nearbySubject : null;
        if (subject != null && visibleSubject(mc) == subject) {
            CAMERA.capture(mc, subject);
        } else if (peer != null && remoteFrame != null && mc.level != null
                && sceneCall.equals(VoiceBridgeCalls.sceneCallId())) {
            CAMERA.capture(mc, remoteFrame, peer);
        }
    }

    private static void resetScene(String call) {
        if (sceneCall.equals(call)) return;
        sceneCall = call;
        remoteFrame = null;
        receivedPayload = sentPayload = "";
        streamOrigin = null;
        streamLevel = null;
        nextScene = 0;
    }

    public static com.google.gson.JsonObject relayScene(com.google.gson.JsonObject lastReply) {
        String call = VoiceBridgeCalls.sceneCallId();
        resetScene(call);
        if (call.isEmpty()) return null;
        String peer = PhoneClient.comms.state.peer();
        if (!peer.matches("[0-9a-f]{64}")) return null;

        var mc = Minecraft.getInstance();
        boolean want = VoiceBridgeCalls.peerCamera() && nearbyStableTicks < 6 && (inHand() || phoneGui());
        var request = new com.google.gson.JsonObject();
        request.addProperty("id", call);
        request.addProperty("peer", peer);
        request.addProperty("want", want);
        if (!lastReply.has("callScene") || !lastReply.get("callScene").isJsonObject()) return request;
        var reply = lastReply.getAsJsonObject("callScene");
        if (!reply.has("id") || !call.equals(reply.get("id").getAsString())) return request;

        if (VoiceBridgeCalls.localCamera() && reply.has("wanted") && reply.get("wanted").getAsBoolean()
                && mc.player != null && mc.level != null && mc.player.isAlive() && !mc.player.isSpectator()) {
            long now = System.nanoTime();
            if (streamLevel != mc.level) {
                streamLevel = mc.level;
                streamOrigin = mc.player.blockPosition();
                streamId = ThreadLocalRandom.current().nextLong();
                nextScene = 0;
            }
            if (now >= nextScene) {
                nextScene = now + SCENE_INTERVAL;
                String frame = CallSceneFrame.collect(mc, streamOrigin, streamId).encode(VoiceBridgeCalls.sceneVersion());
                if (!frame.isEmpty()) sentPayload = frame;
            }
            // The relay keeps only the last envelope, including polls between samples.
            if (!sentPayload.isEmpty()) request.addProperty("frame", sentPayload);
        } else {
            sentPayload = "";
            nextScene = 0;
        }

        if (want && reply.has("frame")) {
            String incoming = reply.get("frame").getAsString();
            if (!incoming.isEmpty() && !receivedPayload.equals(incoming)) {
                receivedPayload = incoming;
                try {
                    var frame = CallSceneFrame.decode(incoming);
                    if (!frame.legacyDelta()) remoteFrame = frame;
                } catch (java.io.IOException | IllegalArgumentException error) {
                    ClientMod.LOG.debug("Ignored invalid relayed phone scene", error);
                }
            }
        }
        return request;
    }

    /** True when the current handset has a frame to show. */
    public static boolean screenReady() {
        if (PhoneHandDisplay.active()) return PhoneHandDisplay.frame() != null;
        if (PhoneHandDisplay.frame() != null) return true;
        if (PhoneWorldPhoto.active()) return PhoneWorldPhoto.handsetFrame() != null;
        if (!VoiceBridgeCalls.peerCamera()) return false;
        return CAMERA.hasPicture();
    }

    private static Player visibleSubject(Minecraft mc) {
        if (!VoiceBridgeCalls.peerCamera() || mc.level == null || mc.player == null
                || !PhoneClient.comms.state.phase().equals("active")) return null;
        var id = VoiceBridgeCalls.videoPeer();
        Player remote = id == null ? null : mc.level.getPlayerByUUID(id);
        if (remote != null && !remote.isInvisibleTo(mc.player)
                && loadedAround(mc, remote)) return remote;
        return null;
    }

    private static boolean loadedAround(Minecraft mc, Player remote) {
        int x = remote.getBlockX(), z = remote.getBlockZ(), radius = CallWorldCamera.RANGE;
        for (int cx = (x - radius) >> 4; cx <= (x + radius) >> 4; cx++) {
            for (int cz = (z - radius) >> 4; cz <= (z + radius) >> 4; cz++) {
                if (!mc.level.getChunkSource().hasChunk(cx, cz)) return false;
            }
        }
        return true;
    }

    static void drawCall(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        drawVideo(g,x,y,w,h);
        drawNick(g,x,y+5,w);
    }

    private static void drawVideo(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        g.fill(x, y, x + w, y + h, 0xff19232d);
        if (!VoiceBridgeCalls.peerCamera() || !CAMERA.hasPicture()) {
            String first = "Ожидание";
            String second = "кадра";
            if (!VoiceBridgeCalls.video()) {
                first = "Аудио";
                second = "звонок";
            } else if (CAMERA.failed()) {
                first = "Камера";
                second = "недоступна";
            } else if (PhoneClient.comms.state.phase().equals("active") && visibleSubject(mc) == null) {
                // Never swap a working picture for a "no camera" label: the peer is simply out of
                // our render distance, so keep saying that we are waiting for their frame.
                first = sceneCall.isEmpty() ? "Вне зоны" : "Ждём";
                second = sceneCall.isEmpty() ? "видимости" : "кадр";
            }
            String status = first + " " + second;
            if (mc.font.width(status) <= w - 4) {
                centered(g, status, x + w / 2, y + h / 2 - 4, 0xffd0dbe8);
            } else {
                centered(g, first, x + w / 2, y + h / 2 - 9, 0xffd0dbe8);
                centered(g, second, x + w / 2, y + h / 2 + 2, 0xffd0dbe8);
            }
            return;
        }
        float aspect = CAMERA.aspect();
        int dw = Math.min(w, Math.max(1, Math.round(h * aspect)));
        int dh = Math.min(h, Math.max(1, Math.round(w / aspect)));
        CAMERA.blit(g, x + (w - dw) / 2, y + (h - dh) / 2, dw, dh, 0, 0);
    }

    public static boolean showingCallHandset() { return inCall(Minecraft.getInstance()) && inHand() && !PhoneWorldPhoto.active(); }

    public static boolean showingHandMenu() { return !PhoneWorldPhoto.active(); }

    public static String handsetKey() {
        return openCall == null ? "" : openCall.getTranslatedKeyMessage().getString();
    }

    public static String handsetStatus() { return phase(); }

    public static String peerName() {
        var mc = Minecraft.getInstance();
        var uuid = VoiceBridgeCalls.videoPeer();
        if (uuid == null) return "";
        var player = mc.level == null ? null : mc.level.getPlayerByUUID(uuid);
        var info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(uuid);
        return player != null ? player.getGameProfile().name() : info != null ? info.getProfile().name() : "";
    }

    private static void drawNick(GuiGraphicsExtractor g, int x, int y, int width) {
        var mc = Minecraft.getInstance();
        var nick = peerName();
        if (width < 18) return;
        if (nick.isEmpty()) return;
        int middle = x + width / 2;
        int half = Math.min(width - 2, mc.font.width(nick) + 10) / 2;
        PhoneButton.rounded(g, middle - half, y - 2, half * 2, 13, 4, 0xa610151e);
        PhoneTypography.centered(g, mc.font, nick, middle, y, 9, width - 10, 0xfff4f6fb);
    }

    static String phase() {
        return switch (PhoneClient.comms.state.phase()) {
            case "incoming" -> "Входящий";
            case "active" -> {
                long seconds = started == 0 ? 0 : (System.nanoTime() - started) / 1_000_000_000L;
                yield String.format(java.util.Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60);
            }
            default -> "Вызов…";
        };
    }

    private static void centered(GuiGraphicsExtractor g, String text, int x, int y, int color) {
        var font = Minecraft.getInstance().font;
        g.text(font, text, x - font.width(text) / 2, y, color, false);
    }

    private PhoneCallView() {}
}
