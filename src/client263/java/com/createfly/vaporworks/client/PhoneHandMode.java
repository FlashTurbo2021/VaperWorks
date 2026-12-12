package com.createfly.vaporworks.client;

import com.createfly.vaporworks.clientonly.ClientMod;
import com.createfly.vaporworks.clientonly.VoiceBridgeCalls;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Keyboard controls for the phone displayed in the player's left hand. */
public final class PhoneHandMode {
    private record Entry(String label, Runnable action) {}

    private static final List<Entry> APPS = List.of(
            app("Телефон", "phone"), app("MAX", "max"), app("Камера", "camera"),
            app("Галерея", "gallery"), app("Настройки", "settings"), app("Домой", "home"));
    private static KeyMapping bind;
    private static Object level;
    private static boolean raised;
    private static int selection;

    private PhoneHandMode() {}

    static void registerKey() {
        bind = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.vaporworks.handset",
                InputConstants.KEY_F6, KeyMapping.Category.MULTIPLAYER));
    }

    static void tick(Minecraft mc) {
        if (mc.level != level || mc.player == null || !mc.player.isAlive() || mc.player.isSpectator()) {
            level = mc.level;
            raised = false;
        }
        if (raised && !calling() && findPhone(mc).isEmpty()) raised = false;
        while (bind.consumeClick()) {
            if (mc.gui.screen() != null || mc.player == null || mc.player.isSpectator() || !mc.player.isAlive()) continue;
            if (!raised && !calling() && findPhone(mc).isEmpty()) {
                mc.gui.hud.setOverlayMessage(Component.literal("Телефон нужен в инвентаре"), false);
                continue;
            }
            raised = !raised;
            selection = 0;
        }
    }

    public static boolean raised() { return raised; }

    static boolean matchesBind(KeyEvent event) { return bind != null && bind.matches(event); }

    static ItemStack findPhone(Minecraft mc) {
        var player = mc.player;
        if (player == null) return ItemStack.EMPTY;
        if (smartphone(player.getMainHandItem())) return player.getMainHandItem();
        if (smartphone(player.getOffhandItem())) return player.getOffhandItem();
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            var stack = inventory.getItem(i);
            if (smartphone(stack)) return stack;
        }
        return ItemStack.EMPTY;
    }

    static boolean smartphone(ItemStack stack) {
        var device = ClientMod.device(stack);
        return device != null && device.model().kind().equals("phone");
    }

    private static boolean calling() { return !PhoneClient.comms.state.phase().equals("idle"); }

    private static Entry app(String label, String id) {
        return new Entry(label, () -> PhoneClient.openFromHand(id));
    }

    private static List<Entry> entries() {
        if (!calling()) return APPS;
        var entries = new ArrayList<Entry>(4);
        entries.add(new Entry("Развернуть", PhoneClient::open));
        if (VoiceBridgeCalls.incoming())
            entries.add(new Entry("Ответить", VoiceBridgeCalls::accept));
        if (VoiceBridgeCalls.canToggleCamera())
            entries.add(new Entry(VoiceBridgeCalls.localCamera() ? "Камера вкл." : "Камера выкл.", VoiceBridgeCalls::toggleCamera));
        if (PhoneClient.comms.state.phase().equals("active"))
            entries.add(new Entry(PhoneClient.callMicrophoneMuted ? "Микрофон выкл." : "Микрофон вкл.", PhoneHandMode::toggleMic));
        entries.add(new Entry("Завершить", VoiceBridgeCalls::hangup));
        return entries;
    }

    private static void toggleMic() {
        PhoneClient.callMicrophoneMuted = !PhoneClient.callMicrophoneMuted;
        PhoneClient.capture = !PhoneClient.callMicrophoneMuted;
        VoiceBridgeCalls.audio((PhoneClient.callMicrophoneMuted ? 1 : 0) | (PhoneClient.callSpeakerMuted ? 2 : 0));
    }

    public static List<String> labels() { return entries().stream().map(Entry::label).toList(); }
    public static int selected() { return Math.min(selection, entries().size() - 1); }

    public static boolean key(int action, KeyEvent event) {
        var mc = Minecraft.getInstance();
        if (!raised || mc.gui.screen() != null || !PhoneCallView.inHand()) return false;
        int key = event.key();
        boolean confirm = key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER;
        boolean close = key == InputConstants.KEY_BACKSPACE;
        int step = key == InputConstants.KEY_LEFT ? -1 : key == InputConstants.KEY_RIGHT ? 1
                : key == InputConstants.KEY_UP ? -2 : key == InputConstants.KEY_DOWN ? 2 : 0;
        if (!confirm && !close && step == 0) return false;
        if (action == InputConstants.PRESS || (step != 0 && action == InputConstants.REPEAT)) {
            var apps = entries();
            int focus = Math.min(selection, apps.size() - 1);
            if (close) raised = false;
            else if (confirm) apps.get(focus).action().run();
            else selection = Math.floorMod(focus + step, apps.size());
        }
        return true;
    }
}
