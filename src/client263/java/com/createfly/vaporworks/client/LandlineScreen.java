package com.createfly.vaporworks.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;

public final class LandlineScreen extends LandlineControls {
    public LandlineScreen(Kind kind, ItemFrame frame) {
        super(kind, frame, new LandlineNumberBook());
    }

    public static Kind kind(ItemStack stack) {
        var match = LandlineControls.kind(stack);
        if (match != null || !stack.is(net.minecraft.world.item.Items.IRON_INGOT)) return match;
        var name = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
        return name != null && name.getString().strip().equalsIgnoreCase("Phone") ? Kind.KEYPAD : null;
    }

    @Override
    protected Kind heldKind(ItemStack stack) { return kind(stack); }

    public static boolean recognizes(ItemStack stack) { return kind(stack) != null; }

    public static String itemModel(ItemStack stack) {
        return kind(stack) == Kind.KEYPAD ? "phone" : LandlineControls.itemModel(stack);
    }

    public static Screen forItem(ItemStack stack, ItemFrame frame, boolean sneaking) {
        Kind kind = kind(stack);
        if (kind == Kind.CELLPHONE) return sneaking ? null : new CellphoneScreen(frame);
        return kind == null ? null : new LandlineScreen(kind, frame);
    }

    @Override
    protected AbstractButton createKey(String label, int x, int y, int w, int h, int color, Runnable action) {
        return new Key(label, x, y, w, h, color, action);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
        g.fill(0, 0, width, height, 0x770a100e);

        boolean rotary = kind.rotary();
        boolean antique = kind == Kind.ANTIQUE;
        int border = rotary ? antique ? 0xff382217 : 0xff171b1d : 0xff605b4d;
        int edge = rotary ? antique ? 0xff81552f : 0xff363b3e : 0xffb7ae96;
        int face = rotary ? antique ? 0xff614027 : 0xff2c3032 : 0xffc8bfa6;
        int highlight = rotary ? antique ? 0xffba8850 : 0xff777c7d : 0xffded5be;
        int ink = rotary ? antique ? 0xfff6d9a2 : 0xffe0e4e1 : 0xff35382d;

        rect(g, 3, 4, WIDTH + 3, HEIGHT + 4, 0x9909100d);
        rect(g, 0, 0, WIDTH, HEIGHT, border);
        rect(g, 1, 1, WIDTH - 2, HEIGHT - 3, edge);
        rect(g, 2, 2, WIDTH - 3, HEIGHT - 5, face);
        rect(g, 2, 2, WIDTH - 3, 4, highlight);
        rect(g, 182, 11, 183, 174, border);
        rect(g, 183, 11, 184, 174, edge);

        if (rotary) {
            drawRotaryHandset(g, antique);
            drawDial(g, antique);
        } else {
            drawKeypadHandset(g);
        }

        int lcd = rotary ? antique ? 0xfff2d59e : 0xffd3d5c6 : 0xffaeb990;
        rect(g, 51, 25, 173, 60, rotary ? border : 0xff4c5142);
        rect(g, 53, 27, 171, 58, rotary ? edge : 0xff87926c);
        rect(g, 54, 29, 170, 57, lcd);
        rect(g, 192, 40, 286, 146, rotary ? border : 0xff9e947b);
        rect(g, 193, 42, 285, 145, rotary ? antique ? 0xffa3774a : 0xff717473 : 0xffdcd0b4);

        g.nextStratum();
        String heading = switch (kind) {
            case KEYPAD, CELLPHONE -> "СТАЦИОНАРНЫЙ";
            case ROTARY -> "ДИСКОВЫЙ";
            case ANTIQUE -> "АНТИКВАРНЫЙ";
        };
        label(g, heading, 51, 11, ink);
        label(g, "КОНТАКТЫ", 193, 20, ink);
        label(g, displayNumber(109), 57, 33, 0xff263321);
        String status = displayStatus();
        float statusScale = Math.min(1f, 109f / Math.max(1, font.width(status)));
        g.pose().pushMatrix();
        g.pose().translate(left + 57, top + 46 + 4 * (1 - statusScale));
        g.pose().scale(statusScale, statusScale);
        g.text(font, status, 0, 0, 0xff364730, false);
        g.pose().popMatrix();
        label(g, directoryStatus(), 197, 51, rotary ? 0xff191c1b : 0xff494331);
        String page = directoryPage();
        label(g, page, 239 - font.width(page) / 2, 162, ink);
        super.extractRenderState(g, mx, my, partial);
    }

    private void drawKeypadHandset(GuiGraphicsExtractor g) {
        rect(g, 8, 19, 41, 169, 0xff827865);
        rect(g, 9, 21, 39, 167, 0xff3b413b);
        rect(g, 12, 15, 35, 47, 0xff1d2521);
        rect(g, 11, 16, 33, 44, 0xff515a51);
        rect(g, 15, 41, 31, 144, 0xff222c26);
        rect(g, 16, 46, 19, 139, 0xff414c41);
        rect(g, 12, 140, 35, 174, 0xff1d2521);
        rect(g, 11, 141, 33, 171, 0xff515a51);
        for (int offset = 0; offset < 8; offset += 3) {
            rect(g, 16, 23 + offset, 28, 24 + offset, 0xff303931);
            rect(g, 16, 151 + offset, 28, 152 + offset, 0xff303931);
        }
    }

    private void drawRotaryHandset(GuiGraphicsExtractor g, boolean antique) {
        int metal = antique ? 0xffc59450 : 0xff606666;
        int grip = antique ? 0xff2f1c14 : 0xff141819;
        rect(g, 14, 43, 32, 144, grip);
        rect(g, 15, 50, 19, 139, antique ? 0xff81552f : 0xff3b4141);
        circle(g, 8, 18, 32, metal);
        circle(g, 12, 21, 24, grip);
        circle(g, 8, 137, 32, metal);
        circle(g, 12, 140, 24, grip);
        if (antique) {
            rect(g, 11, 12, 14, 15, metal);
            rect(g, 33, 167, 36, 170, metal);
        }
    }

    private void drawDial(GuiGraphicsExtractor g, boolean antique) {
        int ring = antique ? 0xffbe8f50 : 0xff9da19e;
        circle(g, RotaryDial.X - 46, RotaryDial.Y - 46, 92, antique ? 0xff351f14 : 0xff141819);
        circle(g, RotaryDial.X - 43, RotaryDial.Y - 43, 86, ring);
        circle(g, RotaryDial.X - 23, RotaryDial.Y - 23, 46, antique ? 0xff614027 : 0xff353a3b);
        circle(g, RotaryDial.X - 16, RotaryDial.Y - 16, 32, antique ? 0xffdbc189 : 0xffc8cec2);
        double rotation = dialRotation();
        for (int i = 0; i < 10; i++) {
            int x = RotaryDial.holeX(i, rotation);
            int y = RotaryDial.holeY(i, rotation);
            circle(g, x - 7, y - 7, 14, 0xff212524);
            String digit = String.valueOf(RotaryDial.digit(i));
            label(g, digit, x - font.width(digit) / 2, y - 4, 0xffeae5d5);
        }
        int stopX = RotaryDial.X + (int) Math.round(41 * Math.cos(RotaryDial.STOP));
        int stopY = RotaryDial.Y + (int) Math.round(41 * Math.sin(RotaryDial.STOP));
        rect(g, stopX - 3, stopY - 1, stopX + 7, stopY + 3, antique ? 0xffffda93 : 0xffe7ebda);
    }

    private void circle(GuiGraphicsExtractor g, int x, int y, int size, int color) {
        PhoneButton.circle(g, left + x, top + y, size, color);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
    }

    private void rect(GuiGraphicsExtractor g, int x, int y, int right, int bottom, int color) {
        g.fill(left + x, top + y, left + right, top + bottom, color);
    }

    private void label(GuiGraphicsExtractor g, String label, int x, int y, int color) {
        g.text(font, label, left + x, top + y, color, false);
    }

    static final class Key extends AbstractButton {
        private final int color;
        private final Runnable action;

        Key(String label, int x, int y, int w, int h, int color, Runnable action) {
            super(x, y, w, h, Component.literal(label));
            this.color = color;
            this.action = action;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }

        @Override
        public void onPress(InputWithModifiers input) {
            action.run();
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float partial) {
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            g.fill(x, y, x + w, y + h, isHoveredOrFocused() && active ? 0xff344632 : 0xff716a58);
            g.fill(x + 1, y + 1, x + w - 1, y + h - 2, active ? color : 0xffbeb59e);
            g.fill(x + 1, y + 1, x + w - 1, y + 2, 0x60ffffff);
            var font = Minecraft.getInstance().font;
            String text = font.plainSubstrByWidth(getMessage().getString(), w - 6);
            g.text(font, text, x + (w - font.width(text)) / 2, y + (h - 8) / 2,
                    active ? 0xff242a21 : 0xff575447, false);
        }
    }
}
