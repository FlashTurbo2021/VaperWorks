package com.createfly.vaporworks.client;

import com.createfly.vaporworks.clientonly.ClientMod;
import com.createfly.vaporworks.clientonly.VoiceBridgeCalls;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.core.BlockPos;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Presentation for the active call, independent of the actual hand slots. */
public final class PhoneCallView {
    private static final CallWorldCamera CAMERA = new CallWorldCamera();
    private static KeyMapping openCall;
    private static long started;
    private static String sceneCall = "", receivedPayload = "", sentPayload = "";
    private static CallSceneFrame remoteFrame;
    private static BlockPos streamOrigin;
    private static Object streamLevel;
    private static long streamId, nextScene;
    private static final long SCENE_INTERVAL = 320_000_000L;

    public static void registerKey() {
        openCall = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.vaporworks.call_screen",
                InputConstants.KEY_F7, KeyMapping.Category.MULTIPLAYER));
    }

    private static boolean inCall(Minecraft mc) {
        return mc.player != null && !mc.player.isSpectator() && mc.player.isAlive()
                && !PhoneClient.comms.state.phase().equals("idle");
    }

    public static boolean inHand() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && !mc.player.isSpectator() && mc.player.isAlive()
                && ((inCall(mc) && worldScreen(mc)) || PhoneWorldPhoto.active())
                && mc.options.getCameraType().isFirstPerson()
                && !mc.gui.hud.isHidden() && !mc.player.isScoping();
    }

    private static boolean worldScreen(Minecraft mc) {
        return mc.gui.screen() == null || mc.gui.screen() instanceof ChatScreen;
    }

    public static void tick(Minecraft mc) {
        if (!inCall(mc)) {
            started = 0;
            CAMERA.close();
            resetScene("");
        } else {
            if (PhoneClient.comms.state.phase().equals("active")) {
                if (started == 0) started = System.nanoTime();
            } else {
                started = 0;
            }
            if (openCall.consumeClick() && worldScreen(mc)) PhoneClient.open();
        }
        while (openCall.consumeClick()) {
            // Discard key repeats and presses made outside a call.
        }
    }

    static boolean matchesOpenKey(net.minecraft.client.input.KeyEvent event) {
        return openCall != null && openCall.matches(event);
    }

    public static boolean phoneGui() {
        var mc = Minecraft.getInstance();
        return inCall(mc) && mc.gui.screen() instanceof PhoneScreen;
    }

    public static boolean hideHeldItem(HumanoidArm arm, ItemStack stack) {
        return inHand() && (arm == HumanoidArm.LEFT || isPhoneItem(stack));
    }

    static boolean isPhoneItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        var device = ClientMod.device(stack);
        return (device != null && device.model().kind().equals("phone"))
                || LandlineControls.kind(stack) == LandlineControls.Kind.CELLPHONE;
    }

    /** Updates the texture binding before the first-person hand pass. */
    public static void bindHandsetDisplay() {
        var photo = PhoneWorldPhoto.handsetFrame();
        CallScreenTexture.bind(PhoneWorldPhoto.active() ? photo : screenReady() ? CAMERA.renderTarget() : null);
    }

    public static void captureCamera() {
        Minecraft mc = Minecraft.getInstance();
        if (PhoneWorldPhoto.active() || !(inHand() || phoneGui()) || !VoiceBridgeCalls.video()) return;
        Player subject = visibleSubject(mc);
        if (subject != null) {
            CAMERA.capture(mc, subject);
        } else if (remoteFrame != null && mc.level != null) {
            var peer = VoiceBridgeCalls.videoPeer();
            if (peer != null) CAMERA.capture(mc, remoteFrame, peer);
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
        boolean want = visibleSubject(mc) == null && (inHand() || phoneGui());
        var request = new com.google.gson.JsonObject();
        request.addProperty("id", call);
        request.addProperty("peer", peer);
        request.addProperty("want", want);
        if (!lastReply.has("callScene") || !lastReply.get("callScene").isJsonObject()) return request;
        var reply = lastReply.getAsJsonObject("callScene");
        if (!reply.has("id") || !call.equals(reply.get("id").getAsString())) return request;

        if (reply.has("wanted") && reply.get("wanted").getAsBoolean()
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
                String frame = CallSceneFrame.collect(mc, streamOrigin, streamId).encode();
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
        if (PhoneWorldPhoto.active()) return PhoneWorldPhoto.handsetFrame() != null;
        if (!VoiceBridgeCalls.video()) return false;
        Player subject = visibleSubject(Minecraft.getInstance());
        return subject != null ? CAMERA.ready(subject) : CAMERA.ready(remoteFrame);
    }

    private static Player visibleSubject(Minecraft mc) {
        if (!VoiceBridgeCalls.video() || mc.level == null || mc.player == null
                || !PhoneClient.comms.state.phase().equals("active")) return null;
        var id = VoiceBridgeCalls.videoPeer();
        Player remote = id == null ? null : mc.level.getPlayerByUUID(id);
        if (remote != null && !remote.isInvisibleTo(mc.player)
                && mc.level.getChunkSource().hasChunk(remote.getBlockX() >> 4, remote.getBlockZ() >> 4)) return remote;
        return null;
    }

    static void drawCall(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        drawVideo(g,x,y,w,h);
        drawNick(g,x,y+5,w);
    }

    private static void drawVideo(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        g.fill(x, y, x + w, y + h, 0xff19232d);
        Player subject = visibleSubject(mc);
        if (subject == null ? !CAMERA.ready(remoteFrame) : !CAMERA.ready(subject)) {
            String first = "Ожидание";
            String second = "кадра";
            if (!VoiceBridgeCalls.video()) {
                first = "Аудио";
                second = "звонок";
            } else if (CAMERA.failed()) {
                first = "Камера";
                second = "недоступна";
            } else if (subject == null && PhoneClient.comms.state.phase().equals("active")) {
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
        float aspect = (float) CallScene.WIDTH / CallScene.HEIGHT;
        float crop = Math.max(0, (1 - (float) w / h / aspect) / 2);
        float verticalCrop = Math.max(0, (1 - (float) h / w * aspect) / 2);
        CAMERA.blit(g, x, y, w, h, crop, verticalCrop);
    }

    public static boolean showingCallHandset() { return inHand() && !PhoneWorldPhoto.active(); }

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
        String text = mc.font.plainSubstrByWidth(nick, width - 12);
        if (text.isEmpty()) return;
        int middle = x + width / 2;
        int half = (mc.font.width(text) + 10) / 2;
        PhoneButton.rounded(g, middle - half, y - 2, half * 2, 13, 4, 0xa610151e);
        centered(g, text, middle, y, 0xfff4f6fb);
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
