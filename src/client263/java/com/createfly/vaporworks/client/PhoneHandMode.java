package com.createfly.vaporworks.client;

import com.createfly.vaporworks.clientonly.ClientMod;
import com.createfly.vaporworks.clientonly.VoiceBridgeCalls;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Launcher navigation for the phone displayed in the player's left hand. */
public final class PhoneHandMode {
    public record App(String id, String label, Identifier icon, int color, int slot) {
        public int position() { return slot % 20; }
    }

    public record Launcher(String style, Identifier wallpaper, String pin, int accent, List<App> apps, int pages) {
        public float iconY(int position) {
            return position >= 16 ? PhoneStyle.dockY(style, 440) / 440f
                    : (PhoneStyle.gridY(style, 440) + position / 4 * PhoneStyle.rowStep(style)) / 440f;
        }
    }

    private record Entry(String label, Runnable action) {}

    private static KeyMapping bind, hingeBind;
    private static Object level;
    private static boolean raised, unfolded;
    private static int selection, page;
    private static Launcher launcher;
    private static String launcherDevice = "", unlockedPin = "";

    private PhoneHandMode() {}

    static void registerKey() {
        bind = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.vaporworks.handset",
                InputConstants.KEY_F6, KeyMapping.Category.MULTIPLAYER));
        hingeBind = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.vaporworks.handset_fold",
                InputConstants.KEY_F8, KeyMapping.Category.MULTIPLAYER));
    }

    static void tick(Minecraft mc) {
        if (mc.level != level || mc.player == null || !mc.player.isAlive() || mc.player.isSpectator()) {
            level = mc.level;
            lower();
            unfolded = false;
        }
        if (raised && !calling()) {
            if (findPhone(mc).isEmpty()) lower();
            else if (mc.gui.screen() == null && !launcherDevice.equals(PhoneClient.device())) refreshLauncher();
        }
        while (bind.consumeClick()) {
            if (mc.gui.screen() != null || mc.player == null || mc.player.isSpectator() || !mc.player.isAlive()) continue;
            if (raised) {
                lower();
                continue;
            }
            if (!calling() && findPhone(mc).isEmpty()) {
                mc.gui.hud.setOverlayMessage(Component.literal("Телефон нужен в инвентаре"), false);
                continue;
            }
            raised = true;
            refreshLauncher();
        }
        while (hingeBind.consumeClick()) {
            if (mc.gui.screen() != null || (!raised && !calling())) continue;
            String model = PhoneCallView.handset(mc.player).model();
            if (foldable(model) && !alwaysOpen(model)) unfolded = !unfolded;
        }
    }

    static void refreshLauncher() {
        if (!raised) return;
        String device = PhoneClient.device();
        if (!launcherDevice.equals(device)) {
            clearUnlock();
            unfolded = false;
            page = 0;
            selection = 0;
            launcherDevice = device;
        }
        launcher = new PhoneScreen(PhoneClient.snapshot()).handLauncher();
        page = Math.min(page, launcher.pages() - 1);
    }

    private static void lower() {
        raised = false;
        launcher = null;
        selection = page = 0;
        clearUnlock();
    }

    static void markUnlocked(String pin) { unlockedPin = pin; }
    static void clearUnlock() { unlockedPin = ""; }
    static boolean unlocked(String pin) { return pin.equals(unlockedPin); }
    public static boolean locked() { return launcher != null && !unlocked(launcher.pin()); }
    public static boolean raised() { return raised; }
    public static boolean unfolded() {
        return unfolded || alwaysOpen(PhoneCallView.handset(Minecraft.getInstance().player).model());
    }

    public static boolean alwaysOpen(String model) { return PhoneFold.of(model) == PhoneFold.FLIP; }
    public static void unfolded(boolean value) { unfolded = value; }
    public static boolean foldable(String model) { return PhoneFold.of(model) != null; }
    public static Launcher launcher() { return launcher; }
    public static int page() { return page; }
    public static int focus() { return Math.min(selection, Math.max(0, apps().size() - 1)); }

    static boolean matchesHingeBind(KeyEvent event) { return hingeBind != null && hingeBind.matches(event); }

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

    private static List<Entry> entries() {
        var entries = new ArrayList<Entry>(4);
        entries.add(new Entry("Открыть", PhoneClient::openCall));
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

    public static List<App> apps() {
        if (launcher == null) return List.of();
        return launcher.apps().stream().filter(app -> app.slot() / 20 == page || app.position() >= 16)
                .sorted(Comparator.comparingInt(App::position)).toList();
    }

    private static void launcherKey(int step, boolean confirm) {
        var apps = apps();
        if (apps.isEmpty()) return;
        int focus = Math.min(selection, apps.size() - 1);
        if (confirm) {
            PhoneClient.openFromHand(locked() ? "home" : apps.get(focus).id());
            return;
        }
        if (Math.abs(step) == 1) {
            int target = focus + step;
            if ((target < 0 || target >= apps.size()) && launcher.pages() > 1) {
                page = Math.floorMod(page + step, launcher.pages());
                target = step > 0 ? 0 : apps().size() - 1;
            }
            selection = Math.floorMod(target, Math.max(1, apps().size()));
        } else {
            var current = apps.get(focus);
            int row = current.position() / 4, column = current.position() % 4;
            int nearest = 100;
            for (int i = 0; i < apps.size(); i++) {
                int pos = apps.get(i).position();
                int rows = (pos / 4 - row) * Integer.signum(step);
                if (rows <= 0) continue;
                int distance = rows * 4 + Math.abs(pos % 4 - column);
                if (distance < nearest) {
                    selection = i;
                    nearest = distance;
                }
            }
        }
    }

    public static boolean key(int action, KeyEvent event) {
        var mc = Minecraft.getInstance();
        if ((!raised && !calling()) || mc.gui.screen() != null || !PhoneCallView.inHand()) return false;
        int key = event.key();
        boolean confirm = key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER;
        boolean close = key == InputConstants.KEY_BACKSPACE;
        int step = key == InputConstants.KEY_LEFT ? -1 : key == InputConstants.KEY_RIGHT ? 1
                : key == InputConstants.KEY_UP ? -4 : key == InputConstants.KEY_DOWN ? 4 : 0;
        if (!confirm && !close && step == 0) return false;
        if (action == InputConstants.PRESS || (step != 0 && action == InputConstants.REPEAT)) {
            if (close) {
                if (!calling()) lower();
            }
            else if (!calling()) launcherKey(step, confirm);
            else {
                var entries = entries();
                int focus = Math.min(selection, entries.size() - 1);
                if (confirm) entries.get(focus).action().run();
                else selection = Math.floorMod(focus + (Math.abs(step) == 4 ? step / 2 : step), entries.size());
            }
        }
        return true;
    }
}
