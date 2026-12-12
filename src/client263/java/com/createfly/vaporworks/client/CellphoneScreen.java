package com.createfly.vaporworks.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.world.entity.decoration.ItemFrame;

/** Call controls for the KSEPSP handheld phone. */
final class CellphoneScreen extends LandlineControls {
    CellphoneScreen(ItemFrame frame) {
        super(Kind.CELLPHONE, frame, new LandlineNumberBook());
    }

    @Override
    protected AbstractButton createKey(String label, int x, int y, int w, int h, int color, Runnable action) {
        return new LandlineScreen.Key(label, x, y, w, h, color, action);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
        g.fill(0, 0, width, height, 0x770a100e);

        // Antenna, plastic shell, speaker and inset monochrome display.
        rect(g, 12, 1, 25, 27, 0xff171c1d);
        rect(g, 15, 2, 23, 25, 0xff545f5d);
        rect(g, 8, 17, 115, 173, 0xff161b1c);
        rect(g, 10, 19, 113, 171, 0xff717c79);
        rect(g, 12, 21, 111, 169, 0xff465553);
        for (int row = 0; row < 3; row++) {
            rect(g, 47, 25 + row * 3, 76, 26 + row * 3, 0xff192422);
        }
        rect(g, 16, 36, 107, 67, 0xff202925);
        rect(g, 18, 38, 105, 65, 0xffacc09b);
        rect(g, 18, 38, 105, 39, 0xff6c835f);

        rect(g, 121, 20, MOBILE_WIDTH, 173, 0xff222b2b);
        rect(g, 122, 21, MOBILE_WIDTH - 1, 171, 0xff53635f);
        rect(g, 126, 41, 222, 142, 0xff364641);

        g.nextStratum();
        label(g, displayNumber(79), 22, 42, 79, 0xff233321);
        label(g, displayStatus(), 22, 54, 79, 0xff31492e);
        label(g, "КОНТАКТЫ", 128, 28, 92, 0xffe5ebe4);
        label(g, directoryStatus(), 130, 48, 89, 0xffe5ebe4);
        String page = directoryPage();
        label(g, page, 174 - font.width(page) / 2, 153, 44, 0xffe5ebe4);

        super.extractRenderState(g, mx, my, partial);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
    }

    private void rect(GuiGraphicsExtractor g, int x, int y, int right, int bottom, int color) {
        g.fill(left + x, top + y, left + right, top + bottom, color);
    }

    private void label(GuiGraphicsExtractor g, String text, int x, int y, int maxWidth, int color) {
        float scale = Math.min(1f, (float) maxWidth / Math.max(1, font.width(text)));
        g.pose().pushMatrix();
        g.pose().translate(left + x, top + y + 4 * (1 - scale));
        g.pose().scale(scale, scale);
        g.text(font, text, 0, 0, color, false);
        g.pose().popMatrix();
    }
}
