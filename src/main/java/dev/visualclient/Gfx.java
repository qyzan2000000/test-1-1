package dev.visualclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;

/**
 * Drawing helpers. Smooth edges come from small pre-made textures drawn one texel per screen pixel,
 * so a rounded box costs seven draws instead of hundreds.
 */
final class Gfx {
    enum Font { UI, SMALL, TITLE }

    private static final Identifier[] DISCS = new Identifier[97];
    private static final Identifier SHADOW = gui("shadow");
    private static final Identifier VIGNETTE = gui("vignette");
    private static final Style[][] FONTS = new Style[Font.values().length][17];
    private static final Map<String, Identifier> ICONS = new HashMap<>();

    private static Identifier gui(String name) {
        return Identifier.fromNamespaceAndPath("visualclient", "textures/gui/" + name + ".png");
    }

    private static float guiScale() {
        return (float) Minecraft.getInstance().getWindow().getGuiScale();
    }

    /** Real screen pixels per unit at the current pose. */
    private static float density(GuiGraphics g) {
        float m00 = g.pose().m00();
        float m01 = g.pose().m01();
        return Math.max(1, guiScale() * (float) Math.sqrt(m00 * m00 + m01 * m01));
    }

    /** Filled rectangle with anti-aliased rounded corners. */
    static void round(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        if (w <= 0 || h <= 0 || (color >>> 24) == 0) return;
        float d = density(g);
        int pw = Math.round(w * d);
        int ph = Math.round(h * d);
        int pr = Math.min(96, Math.min(Math.round(r * d), Math.min(pw, ph) / 2));
        if (pr < 1) {
            g.fill(x, y, x + w, y + h, color);
            return;
        }
        if (DISCS[pr] == null) DISCS[pr] = gui("c" + pr);
        Identifier disc = DISCS[pr];
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(1 / d, 1 / d);
        corner(g, disc, 0, 0, 0, 0, pr, color);
        corner(g, disc, pw - pr, 0, pr, 0, pr, color);
        corner(g, disc, 0, ph - pr, 0, pr, pr, color);
        corner(g, disc, pw - pr, ph - pr, pr, pr, pr, color);
        if (pw > pr * 2) {
            g.fill(pr, 0, pw - pr, pr, color);
            g.fill(pr, ph - pr, pw - pr, ph, color);
        }
        if (ph > pr * 2) g.fill(0, pr, pw, ph - pr, color);
        g.pose().popMatrix();
    }

    private static void corner(GuiGraphics g, Identifier disc, int x, int y, int u, int v, int r, int color) {
        g.blit(RenderPipelines.GUI_TEXTURED, disc, x, y, u, v, r, r, r * 2, r * 2, color);
    }

    /** A panel with a thin coloured rim. */
    static void card(GuiGraphics g, int x, int y, int w, int h, int r, int fill, int rim) {
        round(g, x, y, w, h, r, rim);
        round(g, x + 1, y + 1, w - 2, h - 2, r - 1, fill);
    }

    /** Soft shadow or glow around a box, in the given colour. */
    static void shadow(GuiGraphics g, int x, int y, int w, int h, int spread, int color) {
        int[] xs = {x - spread, x + spread, x + w - spread, x + w + spread};
        int[] ys = {y - spread, y + spread, y + h - spread, y + h + spread};
        int[] uv = {0, 24, 40, 64};
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                if (row == 1 && col == 1) continue; // the box itself covers the middle
                g.blit(RenderPipelines.GUI_TEXTURED, SHADOW, xs[col], ys[row], uv[col], uv[row],
                        xs[col + 1] - xs[col], ys[row + 1] - ys[row],
                        uv[col + 1] - uv[col], uv[row + 1] - uv[row], 64, 64, color);
            }
        }
    }

    static void vignette(GuiGraphics g, int color) {
        if ((color >>> 24) == 0) return;
        g.blit(RenderPipelines.GUI_TEXTURED, VIGNETTE, 0, 0, 0, 0, g.guiWidth(), g.guiHeight(),
                256, 256, 256, 256, color);
    }

    /** One of the category icons, 10 units square. */
    static void icon(GuiGraphics g, String name, int x, int y, int color) {
        float d = density(g);
        int size = Math.max(1, Math.min(8, Math.round(d)));
        String key = name + "_" + size;
        Identifier texture = ICONS.computeIfAbsent(key, k -> gui("icon_" + k));
        g.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0, 0, 10, 10, size * 10, size * 10,
                size * 10, size * 10, color);
    }

    /** A straight line with round ends. */
    static void line(GuiGraphics g, float ax, float ay, float bx, float by, float thick, int color) {
        float length = (float) Math.hypot(bx - ax, by - ay);
        g.pose().pushMatrix();
        g.pose().translate(ax, ay);
        g.pose().rotate((float) Math.atan2(by - ay, bx - ax));
        g.pose().scale(0.25F, 0.25F); // quarter units, so thin lines keep their shape
        round(g, Math.round(-thick * 2), Math.round(-thick * 2), Math.round((length + thick) * 4),
                Math.round(thick * 4), Math.round(thick * 2), color);
        g.pose().popMatrix();
    }

    /** A circle outline. */
    static void ring(GuiGraphics g, float cx, float cy, float radius, float thick, int color) {
        int parts = 24;
        for (int i = 0; i < parts; i++) {
            double a = Math.PI * 2 * i / parts;
            double b = Math.PI * 2 * (i + 1) / parts;
            line(g, cx + (float) Math.cos(a) * radius, cy + (float) Math.sin(a) * radius,
                    cx + (float) Math.cos(b) * radius, cy + (float) Math.sin(b) * radius, thick, color);
        }
    }

    static void disc(GuiGraphics g, float cx, float cy, float radius, int color) {
        line(g, cx, cy, cx, cy, radius * 2, color);
    }

    /** The smooth font matched exactly to the screen, or the vanilla one. */
    private static Component styled(String text, Font font, float density) {
        if (!Modules.get("Smooth Text").on) return Component.literal(text);
        int half = Math.max(2, Math.min(16, Math.round(density * 2)));
        Style style = FONTS[font.ordinal()][half];
        if (style == null) {
            String name = font.name().toLowerCase(java.util.Locale.ROOT) + "_" + half;
            style = Style.EMPTY.withFont(
                    new FontDescription.Resource(Identifier.fromNamespaceAndPath("visualclient", name)));
            FONTS[font.ordinal()][half] = style;
        }
        return Component.literal(text).withStyle(style);
    }

    static void draw(GuiGraphics g, Font font, String text, int x, int y, int color) {
        g.drawString(Minecraft.getInstance().font, styled(text, font, density(g)), x, y, color, false);
    }

    static void text(GuiGraphics g, String text, int x, int y, int color) {
        draw(g, Font.UI, text, x, y, color);
    }

    static void shadowText(GuiGraphics g, String text, int x, int y, int color) {
        g.drawString(Minecraft.getInstance().font, styled(text, Font.UI, density(g)), x, y, color, true);
    }

    static int width(Font font, String text) {
        return Minecraft.getInstance().font.width(styled(text, font, guiScale()));
    }

    static int width(String text) {
        return width(Font.UI, text);
    }

    /** Shortens text with dots so it never runs out of its box. */
    static String fit(Font font, String text, int room) {
        if (width(font, text) <= room) return text;
        int end = text.length();
        while (end > 0 && width(font, text.substring(0, end) + "...") > room) end--;
        return text.substring(0, end).stripTrailing() + "...";
    }
}
