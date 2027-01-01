package dev.visualclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

final class Gfx {
    /** Filled rectangle with rounded corners. */
    static void round(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        for (int i = 0; i < r; i++) {
            double d = r - i - 0.5;
            int inset = (int) Math.round(r - Math.sqrt(r * r - d * d));
            g.fill(x + inset, y + i, x + w - inset, y + i + 1, color);
            g.fill(x + inset, y + h - i - 1, x + w - inset, y + h - i, color);
        }
        g.fill(x, y + r, x + w, y + h - r, color);
    }

    /** A panel with a thin coloured rim. */
    static void card(GuiGraphics g, int x, int y, int w, int h, int r, int fill, int rim) {
        round(g, x, y, w, h, r, rim);
        round(g, x + 1, y + 1, w - 2, h - 2, r - 1, fill);
    }

    static void text(GuiGraphics g, String text, int x, int y, int color) {
        g.drawString(Minecraft.getInstance().font, text, x, y, color, false);
    }

    static int width(String text) {
        return Minecraft.getInstance().font.width(text);
    }
}
