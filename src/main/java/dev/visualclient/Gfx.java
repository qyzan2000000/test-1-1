package dev.visualclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/** Drawing helpers that work in real screen pixels, so edges and text stay smooth. */
final class Gfx {
    private static final Style[] FONTS = new Style[8];

    /** Real screen pixels per unit at the current pose. */
    private static float density(GuiGraphics g) {
        float s = (float) Minecraft.getInstance().getWindow().getGuiScale() * Math.abs(g.pose().m00());
        return Math.max(1, s);
    }

    private static void fade(GuiGraphics g, int x0, int y0, int x1, int y1, int color, float cover) {
        int a = Math.round((color >>> 24) * Math.min(1, cover));
        if (a > 0 && x1 > x0) g.fill(x0, y0, x1, y1, (a << 24) | (color & 0xFFFFFF));
    }

    /** Filled rectangle with anti-aliased rounded corners. */
    static void round(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        if (w <= 0 || h <= 0) return;
        float d = density(g);
        int pw = Math.round(w * d);
        int ph = Math.round(h * d);
        float pr = Math.max(0, Math.min(r * d, Math.min(pw, ph) / 2F));
        int rows = (int) Math.ceil(pr);
        rows = Math.min(rows, ph / 2);

        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(1 / d, 1 / d);
        float[] inset = new float[4];
        for (int row = 0; row < rows; row++) {
            float low = pr;
            float high = 0;
            for (int s = 0; s < 4; s++) {
                float dy = Math.max(0, pr - (row + (s + 0.5F) / 4));
                inset[s] = pr - (float) Math.sqrt(Math.max(0, pr * pr - dy * dy));
                low = Math.min(low, inset[s]);
                high = Math.max(high, inset[s]);
            }
            int from = (int) Math.floor(low);
            int solid = (int) Math.ceil(high);
            fade(g, solid, row, pw - solid, row + 1, color, 1);
            fade(g, solid, ph - row - 1, pw - solid, ph - row, color, 1);
            for (int px = from; px < solid; px++) {
                float cover = 0;
                for (float in : inset) cover += Math.max(0, Math.min(1, px + 1 - in));
                cover /= 4;
                fade(g, px, row, px + 1, row + 1, color, cover);
                fade(g, pw - px - 1, row, pw - px, row + 1, color, cover);
                fade(g, px, ph - row - 1, px + 1, ph - row, color, cover);
                fade(g, pw - px - 1, ph - row - 1, pw - px, ph - row, color, cover);
            }
        }
        fade(g, 0, rows, pw, ph - rows, color, 1);
        g.pose().popMatrix();
    }

    /** A straight line with round ends and smooth edges. */
    static void line(GuiGraphics g, float ax, float ay, float bx, float by, float thick, int color) {
        float pad = thick / 2 + 1;
        float vx = bx - ax;
        float vy = by - ay;
        float len = vx * vx + vy * vy;
        shape(g, Math.min(ax, bx) - pad, Math.min(ay, by) - pad, Math.max(ax, bx) + pad, Math.max(ay, by) + pad,
                color, (x, y) -> {
                    float t = len == 0 ? 0 : Math.max(0, Math.min(1, ((x - ax) * vx + (y - ay) * vy) / len));
                    return (float) Math.hypot(x - ax - vx * t, y - ay - vy * t) - thick / 2;
                });
    }

    /** A smooth circle outline. */
    static void ring(GuiGraphics g, float cx, float cy, float radius, float thick, int color) {
        float pad = radius + thick / 2 + 1;
        shape(g, cx - pad, cy - pad, cx + pad, cy + pad, color,
                (x, y) -> Math.abs((float) Math.hypot(x - cx, y - cy) - radius) - thick / 2);
    }

    static void disc(GuiGraphics g, float cx, float cy, float radius, int color) {
        line(g, cx, cy, cx, cy, radius * 2, color);
    }

    private interface Distance {
        float at(float x, float y);
    }

    /** Fills every screen pixel according to how far inside the shape it is. */
    private static void shape(GuiGraphics g, float x0, float y0, float x1, float y1, int color, Distance shape) {
        float d = density(g);
        g.pose().pushMatrix();
        g.pose().scale(1 / d, 1 / d);
        int left = (int) Math.floor(x0 * d);
        int right = (int) Math.ceil(x1 * d);
        for (int py = (int) Math.floor(y0 * d); py < (int) Math.ceil(y1 * d); py++) {
            int run = left;
            float last = 0;
            for (int px = left; px <= right; px++) {
                float cover = 0;
                if (px < right) {
                    cover = 0.5F - shape.at((px + 0.5F) / d, (py + 0.5F) / d) * d;
                    cover = Math.round(Math.max(0, Math.min(1, cover)) * 32) / 32F;
                }
                if (cover != last) {
                    fade(g, run, py, px, py + 1, color, last);
                    run = px;
                    last = cover;
                }
            }
        }
        g.pose().popMatrix();
    }

    /** A panel with a thin coloured rim. */
    static void card(GuiGraphics g, int x, int y, int w, int h, int r, int fill, int rim) {
        round(g, x, y, w, h, r, rim);
        round(g, x + 1, y + 1, w - 2, h - 2, r - 1, fill);
    }

    /** The smooth font, rendered at whichever sharpness matches the screen, or the vanilla one. */
    private static Component styled(String text, float density) {
        if (!Modules.get("Smooth Text").on) return Component.literal(text);
        int i = Math.max(1, Math.min(8, Math.round(density)));
        if (FONTS[i - 1] == null) {
            FONTS[i - 1] = Style.EMPTY.withFont(
                    new FontDescription.Resource(Identifier.fromNamespaceAndPath("visualclient", "smooth" + i)));
        }
        return Component.literal(text).withStyle(FONTS[i - 1]);
    }

    static void text(GuiGraphics g, String text, int x, int y, int color) {
        g.drawString(Minecraft.getInstance().font, styled(text, density(g)), x, y, color, false);
    }

    static void shadowText(GuiGraphics g, String text, int x, int y, int color) {
        g.drawString(Minecraft.getInstance().font, styled(text, density(g)), x, y, color, true);
    }

    static int width(String text) {
        return Minecraft.getInstance().font.width(styled(text, (float) Minecraft.getInstance().getWindow().getGuiScale()));
    }
}
