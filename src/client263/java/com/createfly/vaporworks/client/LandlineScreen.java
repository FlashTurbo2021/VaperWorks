package com.createfly.vaporworks.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.decoration.ItemFrame;

public final class LandlineScreen extends LandlineControls {
    public LandlineScreen(ItemFrame frame) {
        super(frame);
    }

    @Override
    protected AbstractButton createKey(String label, int x, int y, int w, int h, int color, Runnable action) {
        return new Key(label, x, y, w, h, color, action);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
        g.fill(0, 0, width, height, 0x770a100e);

        rect(g, 3, 4, WIDTH + 3, HEIGHT + 4, 0x9909100d);
        rect(g, 0, 0, WIDTH, HEIGHT, 0xff605b4d);
        rect(g, 1, 1, WIDTH - 2, HEIGHT - 3, 0xffb7ae96);
        rect(g, 2, 2, WIDTH - 3, HEIGHT - 5, 0xffc8bfa6);
        rect(g, 2, 2, WIDTH - 3, 4, 0xffded5be);
        rect(g, 182, 11, 183, 174, 0xff958d77);
        rect(g, 183, 11, 184, 174, 0xffded5be);

        // Handset cradle and receiver.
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

        rect(g, 51, 25, 173, 60, 0xff4c5142);
        rect(g, 53, 27, 171, 58, 0xff87926c);
        rect(g, 54, 29, 170, 57, 0xffaeb990);
        rect(g, 192, 40, 286, 146, 0xff9e947b);
        rect(g, 193, 42, 285, 145, 0xffdcd0b4);

        g.nextStratum();
        label(g, "СТАЦИОНАРНЫЙ", 51, 11, 0xff35382d);
        label(g, "ДОБАВОЧНЫЕ", 193, 20, 0xff35382d);
        label(g, font.plainSubstrByWidth(displayNumber(), 109), 57, 33, 0xff263321);
        label(g, font.plainSubstrByWidth(displayStatus(), 109), 57, 46, 0xff364730);
        label(g, directoryStatus(), 197, 51, 0xff494331);
        String page = directoryPage();
        label(g, page, 239 - font.width(page) / 2, 162, 0xff494331);
        super.extractRenderState(g, mx, my, partial);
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

    private static final class Key extends AbstractButton {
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
