package com.createfly.vaporworks.client;

import com.createfly.vaporworks.clientonly.RelayClient;
import com.createfly.vaporworks.clientonly.VoiceBridgeCalls;
import com.mojang.blaze3d.platform.InputConstants;
import com.google.gson.JsonArray;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

abstract class LandlineControls extends Screen {
    protected static final int WIDTH = 296, HEIGHT = 184;
    private static final int PAGE_SIZE = 5;
    private static final int MAX_DIGITS = 9;

    public enum Kind {
        KEYPAD("Стационарный телефон"), ROTARY("Старый телефон"), ANTIQUE("Антикварный телефон");

        final String label;

        Kind(String label) {
            this.label = label;
        }
    }

    protected final Kind kind;
    private final RotaryDial dial = new RotaryDial();

    private record Contact(String account, String name) {}

    private final ItemFrame frame;
    private final Map<String, String> extensions = new HashMap<>();
    private List<Contact> contacts = List.of();
    private JsonArray lastDirectory;
    private String digits = "", feedback = "", previousPhase = "idle";
    private String ownedPeer;
    private int page;
    protected int left, top;
    private final List<AbstractButton> dialKeys = new ArrayList<>();
    private final List<AbstractButton> directoryKeys = new ArrayList<>();
    private AbstractButton call, hangup, previous, next;

    protected LandlineControls(Kind kind, ItemFrame frame) {
        super(Component.literal(kind.label));
        this.kind = kind;
        this.frame = frame;
    }

    public static boolean recognizes(ItemStack stack) {
        return kind(stack) != null;
    }

    public static Kind kind(ItemStack stack) {
        if (!stack.is(Items.IRON_INGOT)) return null;
        var name = stack.get(DataComponents.CUSTOM_NAME);
        if (name == null) return null;
        return switch (name.getString()) {
            case "Phone", "Телефон" -> Kind.KEYPAD;
            case "Old Phone", "Старый телефон" -> Kind.ROTARY;
            case "Antique Phone", "Антикварный телефон" -> Kind.ANTIQUE;
            default -> null;
        };
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
        dialKeys.clear();
        directoryKeys.clear();
        if (kind == Kind.KEYPAD) {
            for (int index = 0; index < 9; index++) {
                char digit = (char) ('1' + index);
                dialKeys.add(key(String.valueOf(digit), 59 + index % 3 * 32, 67 + index / 3 * 22, 28, 18,
                        0xffd5d0bd, () -> append(digit)));
            }
            dialKeys.add(key("Сбр", 59, 133, 28, 18, 0xffd5d0bd, () -> setDigits("")));
            dialKeys.add(key("0", 91, 133, 28, 18, 0xffd5d0bd, () -> append('0')));
            dialKeys.add(key("←", 123, 133, 28, 18, 0xffd5d0bd, this::backspace));
        } else {
            dialKeys.add(key("Сбр", 53, 135, 24, 16, 0xffd5d0bd, () -> setDigits("")));
            dialKeys.add(key("←", 149, 135, 24, 16, 0xffd5d0bd, this::backspace));
        }
        call = key("Вызов", 51, 157, 59, 18, 0xff93ad87, this::call);
        hangup = key("Отбой", 114, 157, 59, 18, 0xffba9389, this::hangup);
        for (int i = 0; i < PAGE_SIZE; i++) {
            final int row = i;
            directoryKeys.add(key("", 193, 50 + i * 19, 92, 17, 0xffe5dbc3, () -> select(row)));
        }
        previous = key("<", 193, 157, 24, 18, 0xffd5d0bd, () -> changePage(-1));
        next = key(">", 261, 157, 24, 18, 0xffd5d0bd, () -> changePage(1));
        updateControls();
    }

    private AbstractButton key(String label, int x, int y, int w, int h, int color, Runnable action) {
        return addRenderableWidget(createKey(label, left + x, top + y, w, h, color, action));
    }

    protected abstract AbstractButton createKey(String label, int x, int y, int w, int h, int color, Runnable action);

    private boolean available() {
        if (minecraft.player == null || !minecraft.player.isAlive()) return false;
        if (frame == null) return kind(minecraft.player.getMainHandItem()) == kind || kind(minecraft.player.getOffhandItem()) == kind;
        return frame.level() == minecraft.level && frame.isAlive()
                && frame.distanceToSqr(minecraft.player) <= 36 && kind(frame.getItem()) == kind;
    }

    @Override
    public void tick() {
        if (!available()) {
            onClose();
            return;
        }
        char digit = dial.finish(dialTime());
        if (digit != 0) append(digit);
        updateControls();
    }

    @Override
    public void removed() {
        if (ownedPeer != null && ownedPeer.equals(PhoneClient.comms.state.peer())) VoiceBridgeCalls.hangup();
        ownedPeer = null;
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private boolean idle() {
        return PhoneClient.comms.state.phase().equals("idle");
    }

    private void updateControls() {
        var directory = RelayClient.list("users");
        if (!directory.equals(lastDirectory)) {
            lastDirectory = directory;
            contacts = directory.asList().stream().map(value -> value.getAsJsonObject())
                    .map(user -> new Contact(user.get("account").getAsString(), user.get("nick").getAsString()))
                    .filter(contact -> !contact.account().equals(RelayClient.account))
                    .sorted(java.util.Comparator.comparing(Contact::account))
                    .toList();
            for (Contact contact : contacts) {
                extensions.computeIfAbsent(contact.account(), ignored -> String.valueOf(extensions.size() + 1));
            }
            contacts = contacts.stream().sorted(java.util.Comparator.comparingInt(c -> Integer.parseInt(extension(c)))).toList();
        }
        String phase = PhoneClient.comms.state.phase();
        if (phase.equals("idle") && !previousPhase.equals("idle")) {
            ownedPeer = null;
            feedback = "Вызов завершён";
        }
        previousPhase = phase;
        boolean idle = idle();
        if (!idle) dial.cancel();
        boolean canDial = idle && !dial.busy();
        for (var key : dialKeys) key.active = canDial;
        call.active = phase.equals("incoming") || (canDial && !digits.isEmpty());
        call.setMessage(Component.literal(phase.equals("incoming") ? "Ответить" : "Вызов"));
        hangup.active = !idle;
        page = Math.min(page, pages() - 1);
        for (int row = 0; row < PAGE_SIZE; row++) {
            int index = page * PAGE_SIZE + row;
            var key = directoryKeys.get(row);
            key.visible = index < contacts.size();
            key.active = canDial;
            if (key.visible) {
                Contact contact = contacts.get(index);
                key.setMessage(Component.literal(extension(contact) + "  " + contact.name()));
            }
        }
        previous.active = page > 0;
        next.active = page + 1 < pages();
    }

    private String extension(Contact contact) {
        return extensions.get(contact.account());
    }

    private int pages() {
        return Math.max(1, (contacts.size() + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    private void changePage(int delta) {
        page += delta;
        updateControls();
    }

    private void select(int row) {
        setDigits(extension(contacts.get(page * PAGE_SIZE + row)));
    }

    private void append(char digit) {
        if (digits.length() < MAX_DIGITS) setDigits(digits + digit);
    }

    private void setDigits(String value) {
        if (!idle() || dial.busy()) return;
        digits = value;
        feedback = "";
        updateControls();
    }

    private void backspace() {
        if (!digits.isEmpty()) setDigits(digits.substring(0, digits.length() - 1));
    }

    private Contact dialedContact() {
        for (Contact contact : contacts) {
            if (extension(contact).equals(digits)) return contact;
        }
        return null;
    }

    private void call() {
        if (!available() || dial.busy()) return;
        var phase = PhoneClient.comms.state.phase();
        if (phase.equals("incoming")) {
            VoiceBridgeCalls.accept();
            if (PhoneClient.comms.state.phase().equals("connecting")) ownedPeer = PhoneClient.comms.state.peer();
        } else if (phase.equals("idle") && !digits.isEmpty()) {
            Contact contact = dialedContact();
            if (contact == null) {
                feedback = "Нет такого номера";
                return;
            }
            VoiceBridgeCalls.call(contact.account());
            if (idle()) {
                feedback = RelayClient.displayStatus();
            } else {
                ownedPeer = PhoneClient.comms.state.peer();
            }
        }
        updateControls();
    }

    private void hangup() {
        VoiceBridgeCalls.hangup();
        updateControls();
    }

    protected String displayNumber() {
        if (!idle()) return PhoneClient.comms.state.name();
        return digits.isEmpty() ? "—" : digits;
    }

    protected String displayStatus() {
        return switch (PhoneClient.comms.state.phase()) {
            case "incoming" -> "Входящий вызов";
            case "outgoing" -> "Вызов…";
            case "connecting" -> "Соединение…";
            case "active" -> "Разговор";
            default -> {
                if (!feedback.isEmpty()) yield feedback;
                Contact contact = dialedContact();
                yield contact != null ? contact.name() : "Наберите добавочный";
            }
        };
    }

    protected String directoryPage() {
        return (page + 1) + " / " + pages();
    }

    protected String directoryStatus() {
        if (!contacts.isEmpty()) return "";
        if (RelayClient.endpoint.isEmpty()) return "Подключите MAX";
        return "Нет контактов";
    }

    protected double dialRotation() {
        return dial.angle(dialTime());
    }

    private static long dialTime() {
        return System.nanoTime() / 1_000_000;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (kind != Kind.KEYPAD && idle() && event.button() == InputConstants.MOUSE_BUTTON_LEFT
                && dial.press(event.x() - left, event.y() - top)) {
            updateControls();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dial.dragging() && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            dial.drag(event.x() - left, event.y() - top);
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (dial.dragging() && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            dial.release(event.x() - left, event.y() - top, dialTime());
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (event.codepoint() >= '0' && event.codepoint() <= '9') {
            append((char) event.codepoint());
            return true;
        }
        return super.charTyped(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        switch (event.key()) {
            case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> {
                if (getFocused() == null) {
                    call();
                    return true;
                }
            }
            case InputConstants.KEY_BACKSPACE -> {
                backspace();
                return true;
            }
        }
        return super.keyPressed(event);
    }
}
