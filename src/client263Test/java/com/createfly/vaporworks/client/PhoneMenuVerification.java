package com.createfly.vaporworks.client;

import com.createfly.vaporworks.PhoneComms;
import com.createfly.vaporworks.PhoneData;
import com.createfly.vaporworks.PhoneGame;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

public final class PhoneMenuVerification implements ClientModInitializer {
    private static final List<String> MENUS = List.of(
            "home", "callmode", "market", "doom", "loot", "solitaire", "durak", "four",
            "navigator", "navstation", "navroute", "telegram", "vpn", "discs", "musicedit",
            "discwrite", "callstandard", "numbers", "organization", "foxcalls", "updates",
            "changelog", "relaysettings", "settings", "firmware", "appearance", "widgets",
            "accent", "strapcolor", "security", "facepreview", "pinsetup", "wallpapers",
            "groupcreate", "groupinfo", "sounds", "music", "boomboxskins", "boombox", "elytra",
            "style", "casino", "contactrequests", "max", "contacts", "phone", "gallery", "attach",
            "photo", "photoshare", "about");

    private int ticks;
    private boolean opening, done;
    private int controls, screens, listRows;

    @Override public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(Minecraft client) {
        if (done) return;
        try {
            if (++ticks > 1200) throw new AssertionError("timed out waiting for fixture world");
            if (!opening) {
                if (client.gui.screen() instanceof AccessibilityOnboardingScreen) client.gui.setScreen(new TitleScreen());
                if (!(client.gui.screen() instanceof TitleScreen)) return;
                opening = true;
                client.createWorldOpenFlows().openWorld("Fixture", () -> {});
                return;
            }
            if (client.player == null || client.level == null || client.gui.screen() != null) return;
            client.options.pauseOnLostFocus = false;
            run(client);
            finish(client, "PASS: " + screens + " menu states, " + controls + " controls in both tab directions, " + listRows + " selectable list rows\n");
        } catch (Throwable error) {
            error.printStackTrace();
            finish(client, "FAIL: " + error + "\n");
        }
    }

    private void run(Minecraft client) throws Exception {
        var item = new ItemStack(Items.IRON_INGOT);
        item.set(DataComponents.CUSTOM_NAME, Component.literal("handset_008"));
        client.player.getInventory().setItem(0, item);
        var contacts = List.of(new PhoneData.Contact("a", "Alpha", true), new PhoneData.Contact("b", "Beta", true));
        var photo = new PhoneData.Message("a", "Alpha", "self", "You", "", 151, "photo", "test-b.png", 0);
        var data = new PhoneData.Snapshot(false, "self", 0, 0, contacts, List.of(photo), List.of(),
                "", 0, 0, 0, 0, 0, 0, 0, false, 0, 0, 0, 0, false, 0, 0, 0, 0);
        var phone = new PhoneScreen(data);
        field("locked").set(phone, false);
        phone.handDisplay(true);
        var pictures = client.gameDirectory.toPath().resolve("screenshots");
        Files.createDirectories(pictures);
        for (String name : List.of("test-a.png", "test-b.png", "test-c.png")) {
            javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(16, 16, 2), "png", pictures.resolve(name).toFile());
        }

        client.gui.setScreen(phone);
        field("numberService").set(phone, true);
        for (String menu : MENUS) {
            open(phone, menu);
            checkTabCycle(phone, menu);
            checkListRows(phone, menu);
        }

        for (int i = 0; i < PhoneGame.IDS.length; i++) {
            method("launchGame", int.class).invoke(phone, i);
            ((PhoneGame) field("game").get(phone)).paused = true;
            phone.rebuildPhone();
            checkTabCycle(phone, PhoneGame.IDS[i] + " paused");
        }

        open(phone, "home");
        phone.keyPressed(new KeyEvent(InputConstants.KEY_F10, InputConstants.KEY_F10, InputConstants.MOD_SHIFT));
        checkTabCycle(phone, "launcher context menu");
        phone.setFocused(null);
        key(phone, InputConstants.KEY_TAB);
        enter(phone);
        require(field("app").get(phone).equals("widgets"), "open widgets from launcher context menu");

        method("openWorldPhoto", String.class).invoke(phone, "");
        checkTabCycle(phone, "camera");
        key(phone, InputConstants.KEY_ESCAPE);

        method("launchApp", String.class).invoke(phone, "browser");
        checkTabCycle(phone, "browser toolbar");
        method("toggleWebMenu").invoke(phone);
        checkTabCycle(phone, "browser menu");
        PhoneBrowser.shutdown();

        for (String phase : List.of("incoming", "calling", "active")) {
            field("comms").set(phone, new PhoneComms.State(phase, "a", "Alpha", true, false, 1, ""));
            open(phone, "callmode");
            checkTabCycle(phone, phase + " call");
        }
        field("comms").set(phone, new PhoneComms.State("idle", "", "", false, false, 0, ""));

        open(phone, "settings");
        key(phone, InputConstants.KEY_DOWN);
        var settings = (PhoneScrollList) phone.getFocused();
        int last = -1;
        var rows = new ArrayList<Integer>();
        do {
            int index = settings.keyboardFocus().index();
            require(index > last, "settings row order");
            rows.add(index);
            last = index;
        } while (settings.keyPressed(new KeyEvent(InputConstants.KEY_DOWN, InputConstants.KEY_DOWN, 0)));
        require(rows.size() > 5, "settings rows selectable");
        phone.rebuildPhone();
        require(phone.getFocused() instanceof PhoneScrollList current && current.keyboardFocus().index() == last,
                "settings row focus survived rebuild");

        open(phone, "groupcreate");
        key(phone, InputConstants.KEY_DOWN);
        key(phone, InputConstants.KEY_DOWN);
        enter(phone);
        require(((java.util.Set<?>) field("selectedMembers").get(phone)).contains("b"), "select second group member");

        field("contact").set(phone, "a");
        open(phone, "max");
        checkTabCycle(phone, "MAX conversation");
        phone.setFocused(null);
        key(phone, InputConstants.KEY_DOWN);
        enter(phone);
        require(field("app").get(phone).equals("photo") && field("picture").get(phone).equals("test-b.png"),
                "open attached photo with keyboard");
        field("contact").set(phone, "");
        open(phone, "gallery");
        key(phone, InputConstants.KEY_DOWN);
        key(phone, InputConstants.KEY_RIGHT);
        enter(phone);
        require(field("picture").get(phone).equals("test-b.png"), "select second gallery photo");

        field("locked").set(phone, true);
        field("lockMode").set(phone, "pin");
        phone.rebuildPhone();
        checkTabCycle(phone, "PIN lock");
    }

    private void checkTabCycle(PhoneScreen phone, String menu) {
        var expected = new HashSet<>();
        for (var child : phone.children()) {
            if (child instanceof AbstractWidget widget && widget.isActive()
                    && widget.getWidth() > 0 && widget.getHeight() > 0
                    && (!(widget instanceof PhoneScrollList list) || list.hasSelectionTarget())) expected.add(widget);
        }
        require(!expected.isEmpty(), menu + " has controls");
        for (int modifiers : new int[]{0, InputConstants.MOD_SHIFT}) {
            var visited = new HashSet<>();
            phone.setFocused(null);
            for (int i = 0; i < expected.size(); i++) {
                phone.keyPressed(new KeyEvent(InputConstants.KEY_TAB, InputConstants.KEY_TAB, modifiers));
                require(visited.add(phone.getFocused()), menu + " repeats a control before visiting all");
            }
            require(visited.equals(expected), menu + " skipped controls");
        }
        screens++;
        controls += expected.size();
    }

    private void checkListRows(PhoneScreen phone, String menu) throws Exception {
        if (!(field("scrollPanel").get(phone) instanceof PhoneScrollList list) || !list.hasSelectionTarget()) return;
        phone.setFocused(list);
        var visited = new ArrayList<Integer>();
        while (list.keyPressed(new KeyEvent(InputConstants.KEY_DOWN, InputConstants.KEY_DOWN, 0))) {
            int index = list.keyboardFocus().index();
            require(visited.isEmpty() || index > visited.getLast(), menu + " list navigation stalled");
            visited.add(index);
        }
        require(!visited.isEmpty(), menu + " list has no reachable entries");
        for (int i = visited.size() - 2; i >= 0; i--) {
            require(list.keyPressed(new KeyEvent(InputConstants.KEY_UP, InputConstants.KEY_UP, 0))
                    && list.keyboardFocus().index() == visited.get(i), menu + " could not navigate back through the list");
        }
        listRows += visited.size();
    }

    private static void open(PhoneScreen phone, String app) throws Exception {
        method("goNow", String.class).invoke(phone, app);
    }

    private static Field field(String name) throws ReflectiveOperationException {
        var field = PhoneScreen.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static Method method(String name, Class<?>... parameters) throws ReflectiveOperationException {
        var method = PhoneScreen.class.getDeclaredMethod(name, parameters);
        method.setAccessible(true);
        return method;
    }

    private static void key(PhoneScreen phone, int key) {
        phone.keyPressed(new KeyEvent(key, key, 0));
    }

    private static void enter(PhoneScreen phone) {key(phone, InputConstants.KEY_RETURN);}

    private static void require(boolean passed, String label) {
        if (!passed) throw new AssertionError(label);
    }

    private void finish(Minecraft client, String outcome) {
        done = true;
        System.out.println("MENU CHECK " + outcome.strip());
        try {
            Files.writeString(client.gameDirectory.toPath().resolve("verification.txt"), outcome);
        } catch (Exception error) {
            throw new IllegalStateException("Could not write menu verification result", error);
        } finally {
            client.stop();
        }
    }
}
