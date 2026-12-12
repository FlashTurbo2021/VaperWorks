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
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public abstract class LandlineControls extends Screen {
    protected static final int WIDTH = 296, HEIGHT = 184;
    protected static final int MOBILE_WIDTH = 228, MOBILE_HEIGHT = 174;
    private static final int PAGE_SIZE = 5;
    private static final int MAX_DIGITS = 9;

    public enum Kind {
        KEYPAD("Стационарный телефон", "phone"), ROTARY("Старый телефон", "old_phone"),
        ANTIQUE("Антикварный телефон", "antique_phone"), CELLPHONE("Мобильный телефон", "cellphone");

        final String label;
        final String model;

        Kind(String label, String model) {
            this.label = label;
            this.model = model;
        }

        boolean rotary() {
            return this == ROTARY || this == ANTIQUE;
        }
    }

    protected final Kind kind;
    private final RotaryDial dial = new RotaryDial();

    protected record Contact(String account, String name, String number) {}

    protected interface NumberBook {
        String provider();
        List<Contact> contacts();
        void dial(String number, BooleanSupplier ready, Consumer<String> done);

        void call(Contact contact, BooleanSupplier ready, Consumer<String> done);
    }

    private final NumberBook numberBook;
    private boolean dialing, ownsNumberCall;
    private int dialRequest;
    private String numberFeedback = "";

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
        this(kind, frame, null);
    }

    protected LandlineControls(Kind kind, ItemFrame frame, NumberBook numberBook) {
        super(Component.literal(kind.label));
        this.kind = kind;
        this.frame = frame;
        this.numberBook = numberBook;
    }

    public static boolean recognizes(ItemStack stack) {
        return kind(stack) != null;
    }

    public static Kind kind(ItemStack stack) {
        var name = stack.get(DataComponents.CUSTOM_NAME);
        if (name == null) return null;
        String label = name.getString();
        if (stack.is(Items.SHIELD)) {
            return label.equals("Cellphone") || label.equals("Мобильный телефон") ? Kind.CELLPHONE : null;
        }
        if (!stack.is(Items.IRON_INGOT)) return null;
        return switch (label) {
            case "Phone", "Телефон" -> Kind.KEYPAD;
            case "Old Phone", "Старый телефон" -> Kind.ROTARY;
            case "Antique Phone", "Антикварный телефон" -> Kind.ANTIQUE;
            default -> null;
        };
    }

    public static String itemModel(ItemStack stack) {
        Kind kind = kind(stack);
        return kind == null ? null : kind.model;
    }

    @Override
    protected void init() {
        boolean mobile = kind == Kind.CELLPHONE;
        left = (width - (mobile ? MOBILE_WIDTH : WIDTH)) / 2;
        top = (height - (mobile ? MOBILE_HEIGHT : HEIGHT)) / 2;
        dialKeys.clear();
        directoryKeys.clear();
        if (!kind.rotary()) {
            int keypadX = mobile ? 15 : 59;
            int keypadY = mobile ? 71 : 67;
            int keyStep = mobile ? 30 : 32;
            int rowStep = mobile ? 18 : 22;
            int keyWidth = mobile ? 26 : 28;
            int keyHeight = mobile ? 15 : 18;
            int color = mobile ? 0xffb4bcb3 : 0xffd5d0bd;
            for (int index = 0; index < 9; index++) {
                char digit = (char) ('1' + index);
                dialKeys.add(key(String.valueOf(digit), keypadX + index % 3 * keyStep,
                        keypadY + index / 3 * rowStep, keyWidth, keyHeight, color, () -> append(digit)));
            }
            int bottom = keypadY + 3 * rowStep;
            dialKeys.add(key("Сбр", keypadX, bottom, keyWidth, keyHeight, color, () -> setDigits("")));
            dialKeys.add(key("0", keypadX + keyStep, bottom, keyWidth, keyHeight, color, () -> append('0')));
            dialKeys.add(key("←", keypadX + 2 * keyStep, bottom, keyWidth, keyHeight, color, this::backspace));
        } else {
            dialKeys.add(key("Сбр", 53, 135, 24, 16, 0xffd5d0bd, () -> setDigits("")));
            dialKeys.add(key("←", 149, 135, 24, 16, 0xffd5d0bd, this::backspace));
        }
        int controlsY = mobile ? 147 : 157;
        call = key("Вызов", mobile ? 12 : 51, controlsY, mobile ? 46 : 59, 18, 0xff93ad87, this::call);
        hangup = key("Отбой", mobile ? 62 : 114, controlsY, mobile ? 46 : 59, 18, 0xffba9389, this::hangup);
        int directoryX = mobile ? 128 : 193;
        int directoryY = mobile ? 45 : 50;
        for (int i = 0; i < PAGE_SIZE; i++) {
            final int row = i;
            directoryKeys.add(key("", directoryX, directoryY + i * 19, 92, 17,
                    mobile ? 0xffc0cab9 : 0xffe5dbc3, () -> select(row)));
        }
        previous = key("<", directoryX, controlsY, 24, 18, 0xffd5d0bd, () -> changePage(-1));
        next = key(">", directoryX + 68, controlsY, 24, 18, 0xffd5d0bd, () -> changePage(1));
        updateControls();
    }

    private AbstractButton key(String label, int x, int y, int w, int h, int color, Runnable action) {
        return addRenderableWidget(createKey(label, left + x, top + y, w, h, color, action));
    }

    protected abstract AbstractButton createKey(String label, int x, int y, int w, int h, int color, Runnable action);

    protected Kind heldKind(ItemStack stack) {
        return kind(stack);
    }

    private boolean available() {
        if (minecraft.player == null || !minecraft.player.isAlive()) return false;
        if (frame == null) return heldKind(minecraft.player.getMainHandItem()) == kind || heldKind(minecraft.player.getOffhandItem()) == kind;
        return frame.level() == minecraft.level && frame.isAlive()
                && frame.distanceToSqr(minecraft.player) <= 36 && heldKind(frame.getItem()) == kind;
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
        dialRequest++;
        dialing = false;
        if ((ownsNumberCall && !idle()) || (ownedPeer != null && ownedPeer.equals(PhoneClient.comms.state.peer()))) {
            VoiceBridgeCalls.hangup();
        }
        ownsNumberCall = false;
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
        if (numberBook == null) {
            updateExtensions();
        } else {
            contacts = numberBook.contacts();
        }
        String phase = PhoneClient.comms.state.phase();
        if (phase.equals("idle") && !previousPhase.equals("idle")) {
            ownedPeer = null;
            ownsNumberCall = false;
            if (numberFeedback.isEmpty()) feedback = "Вызов завершён";
        }
        previousPhase = phase;
        boolean idle = idle();
        if (!idle) dial.cancel();
        boolean canDial = idle && !dial.busy() && !dialing;
        for (var key : dialKeys) key.active = canDial;
        call.active = phase.equals("incoming") || (canDial && !digits.isEmpty());
        call.setMessage(Component.literal(phase.equals("incoming") ? "Ответить" : "Вызов"));
        hangup.active = !idle || dialing;
        page = Math.min(page, pages() - 1);
        for (int row = 0; row < PAGE_SIZE; row++) {
            int index = page * PAGE_SIZE + row;
            var key = directoryKeys.get(row);
            key.visible = index < contacts.size();
            key.active = canDial;
            if (key.visible) {
                Contact contact = contacts.get(index);
                key.setMessage(Component.literal(numberBook == null ? extension(contact) + "  " + contact.name() : contact.name()));
            }
        }
        previous.active = page > 0;
        next.active = page + 1 < pages();
    }

    private void updateExtensions() {
        var directory = RelayClient.list("users");
        if (!directory.equals(lastDirectory)) {
            lastDirectory = directory;
            contacts = directory.asList().stream().map(value -> value.getAsJsonObject())
                    .map(user -> new Contact(user.get("account").getAsString(), user.get("nick").getAsString(), ""))
                    .filter(contact -> !contact.account().equals(RelayClient.account))
                    .sorted(java.util.Comparator.comparing(Contact::account))
                    .toList();
            for (Contact contact : contacts) {
                extensions.computeIfAbsent(contact.account(), ignored -> String.valueOf(extensions.size() + 1));
            }
            contacts = contacts.stream().sorted(java.util.Comparator.comparingInt(c -> Integer.parseInt(extension(c)))).toList();
        }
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
        int index = page * PAGE_SIZE + row;
        if (index >= contacts.size()) return;
        Contact contact = contacts.get(index);
        if (numberBook == null) setDigits(extension(contact));
        else startNumberCall(contact);
    }

    private void append(int character) {
        int max = numberBook == null ? MAX_DIGITS : 128;
        String next = digits + Character.toString(character);
        if (next.length() <= max) setDigits(next);
    }

    private void setDigits(String value) {
        if (!idle() || dial.busy() || dialing) return;
        digits = value;
        feedback = numberFeedback = "";
        updateControls();
    }

    private void backspace() {
        if (!digits.isEmpty()) setDigits(digits.substring(0, digits.offsetByCodePoints(digits.length(), -1)));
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
            if (numberBook != null) {
                startNumberCall(null);
                return;
            }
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

    private void startNumberCall(Contact contact) {
        if (!available() || !idle() || dial.busy() || dialing) return;
        int request = ++dialRequest;
        dialing = true;
        feedback = numberFeedback = "";
        BooleanSupplier ready = () -> request == dialRequest && available();
        Consumer<String> done = error -> {
            if (request != dialRequest) return;
            dialing = false;
            feedback = error;
            ownsNumberCall = error.isEmpty() && !idle();
            updateControls();
        };
        if (contact == null) numberBook.dial(digits.strip(), ready, done);
        else numberBook.call(contact, ready, done);
        updateControls();
    }

    public void numberFeedback(String status) {
        numberFeedback = status;
    }

    private void hangup() {
        if (dialing) {
            dialRequest++;
            dialing = false;
        } else {
            VoiceBridgeCalls.hangup();
        }
        updateControls();
    }

    protected String displayNumber() {
        if (!idle()) return PhoneClient.comms.state.name();
        return digits.isEmpty() ? "—" : digits;
    }

    protected String displayNumber(int width) {
        return font.plainSubstrByWidth(displayNumber(), width, numberBook != null && idle());
    }

    protected String displayStatus() {
        return switch (PhoneClient.comms.state.phase()) {
            case "incoming" -> "Входящий вызов";
            case "outgoing" -> "Вызов…";
            case "connecting" -> "Соединение…";
            case "active" -> "Разговор";
            default -> {
                if (dialing) yield "Поиск номера…";
                if (!numberFeedback.isEmpty()) yield numberFeedback;
                if (!feedback.isEmpty()) yield feedback;
                if (numberBook != null) yield numberBook.provider();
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
        if (numberBook == null && RelayClient.endpoint.isEmpty()) return "Подключите MAX";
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
        if (kind.rotary() && idle() && !dialing && event.button() == InputConstants.MOUSE_BUTTON_LEFT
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
        int character = event.codepoint();
        if (character >= '0' && character <= '9'
                || numberBook != null && !Character.isISOControl(character)) {
            append(character);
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
