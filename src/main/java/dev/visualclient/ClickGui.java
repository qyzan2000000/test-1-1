package dev.visualclient;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Left click toggles a feature, right click opens its settings. */
final class ClickGui extends Screen {
    private static final int W = 520, H = 300, SIDE = 122, CARD = 187, ROW = 17;
    private static final int HEAD = 34, TOP = 46, FOOT = 18;
    private static final int TEXT = 0xFFF0EEFF, MUTED = 0xFF8E89B0, CARD_BG = 0xFF17142A, RIM = 0x14FFFFFF;

    private static String category = "HUD";
    private static Module open;
    private static float scroll;
    private String search = "";
    private Module binding;
    private Setting dragging;
    private int dragX, dragW;

    private float scale = 1;
    private int left, top;
    private final Map<Object, Float> eased = new HashMap<>();
    private long lastFrame = System.nanoTime();
    private float step, opened;

    ClickGui() {
        super(Component.literal("Visual Client"));
    }

    // ---------------------------------------------------------------- layout

    private record Card(Module module, int x, int y, int h) {
    }

    private List<Module> shown() {
        List<Module> out = new ArrayList<>();
        String needle = search.toLowerCase(Locale.ROOT);
        for (Module m : Modules.all()) {
            boolean match = needle.isEmpty() ? m.category.equals(category)
                    : (m.name + " " + m.info).toLowerCase(Locale.ROOT).contains(needle);
            if (match) out.add(m);
        }
        return out;
    }

    private static int height(Module m) {
        return m == open ? HEAD + (m.settings.size() + 1) * ROW + 6 : HEAD;
    }

    /** Two columns; each card goes to the shorter one. */
    private List<Card> cards() {
        List<Card> out = new ArrayList<>();
        int[] y = {0, 0};
        for (Module m : shown()) {
            int col = y[1] < y[0] ? 1 : 0;
            out.add(new Card(m, SIDE + 8 + col * (CARD + 8), TOP + y[col], height(m)));
            y[col] += height(m) + 6;
        }
        return out;
    }

    private float maxScroll() {
        int bottom = 0;
        for (Card c : cards()) bottom = Math.max(bottom, c.y + c.h);
        return Math.max(0, bottom - (H - FOOT - 2));
    }

    // ---------------------------------------------------------------- drawing

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Module dim = Modules.get("Menu Dim");
        if (dim.on) g.fill(0, 0, width, height, Theme.alpha(0x05040C, dim.get("Strength")));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        long now = System.nanoTime();
        step = Math.min(1, (now - lastFrame) / 90_000_000F); // how far animations move this frame
        lastFrame = now;
        opened = Math.min(1, opened + step * 0.6F);
        scale = Math.min(1, Math.min((width - 8F) / W, (height - 8F) / H));
        left = Math.round((width - W * scale) / 2);
        top = Math.round((height - H * scale) / 2 + (1 - opened) * (1 - opened) * 14);
        int mx = (int) ((mouseX - left) / scale);
        int my = (int) ((mouseY - top) / scale);
        int accent = Theme.accent(0);

        g.pose().pushMatrix();
        g.pose().translate(left, top);
        g.pose().scale(scale, scale);

        Gfx.shadow(g, 0, 0, W, H, 22, 0xC0000000);
        Gfx.shadow(g, 0, 0, W, H, 10, Theme.alpha(accent, 0.35F));
        Gfx.card(g, 0, 0, W, H, 11, 0xFA0F0D1C, 0x30FFFFFF);

        sidebar(g, mx, my);

        // header: where you are, and search
        long inCategory = Modules.all().stream().filter(m -> m.category.equals(category)).count();
        long onHere = Modules.all().stream().filter(m -> m.category.equals(category) && m.on).count();
        Gfx.draw(g, Gfx.Font.TITLE, search.isEmpty() ? category : "Search", SIDE + 9, 11, TEXT);
        Gfx.draw(g, Gfx.Font.SMALL, search.isEmpty() ? onHere + " of " + inCategory + " enabled"
                : shown().size() + " results", SIDE + 9, 27, MUTED);
        int sx = W - 168;
        Gfx.card(g, sx, 12, 158, 22, 11, CARD_BG, search.isEmpty() ? RIM : accent);
        Gfx.text(g, search.isEmpty() ? "Type to search" : search + "_", sx + 12, 19, search.isEmpty() ? MUTED : TEXT);

        scroll = Mth.clamp(scroll, 0, maxScroll());
        g.enableScissor(SIDE + 4, TOP - 2, W - 4, H - FOOT);
        for (Card c : cards()) {
            int y = c.y - (int) scroll;
            if (y < H && y + c.h > TOP - 2) card(g, c, y, mx, my); // skip what is scrolled away
        }
        g.disableScissor();

        float max = maxScroll();
        if (max > 0) { // scroll bar
            int track = H - FOOT - TOP;
            int thumb = Math.max(20, (int) (track * track / (track + max)));
            Gfx.round(g, W - 5, TOP + (int) ((track - thumb) * scroll / max), 2, thumb, 1, Theme.alpha(accent, 0.8F));
        }

        Gfx.draw(g, Gfx.Font.SMALL, "Left click to toggle, right click to customize", SIDE + 9, H - 12, MUTED);
        g.pose().popMatrix();
    }

    /** Moves a value smoothly toward its goal. */
    private float ease(Object key, boolean on) {
        float goal = on ? 1 : 0;
        float value = eased.getOrDefault(key, goal);
        value = Mth.lerp(step, value, goal);
        eased.put(key, value);
        return value;
    }

    private static int mix(float t, int from, int to) {
        return ARGB.srgbLerp(Mth.clamp(t, 0, 1), from, to);
    }

    private void sidebar(GuiGraphics g, int mx, int my) {
        int accent = Theme.accent(0);
        Gfx.round(g, 6, 6, SIDE - 10, H - 12, 8, 0xFF151226);
        Gfx.round(g, 14, 13, 18, 18, 6, accent);
        Gfx.icon(g, "visuals", 18, 17, 0xFFFFFFFF);
        Gfx.draw(g, Gfx.Font.TITLE, "Visual", 38, 14, TEXT);
        Gfx.draw(g, Gfx.Font.SMALL, "client", 38, 26, accent);
        int y = 44;
        for (String c : Modules.CATEGORIES) {
            boolean selected = search.isEmpty() && c.equals(category);
            float glow = ease("tab" + c, selected);
            float hover = ease("hover" + c, inside(mx, my, 12, y, SIDE - 22, 22));
            int fill = mix(glow, Theme.alpha(0xFFFFFF, 0.05F * hover), Theme.alpha(accent, 0.22F));
            Gfx.round(g, 12, y, SIDE - 22, 22, 6, fill);
            if (glow > 0.05F) Gfx.round(g, 12, y + 5, 3, 12, 1, Theme.alpha(accent, glow));
            int color = mix(glow, MUTED, TEXT);
            Gfx.icon(g, c.toLowerCase(Locale.ROOT), 21, y + 6, mix(glow, MUTED, accent));
            Gfx.text(g, c, 37, y + 7, color);
            y += 24;
        }
        sideButton(g, "Edit HUD", H - 58, mx, my);
        sideButton(g, "Close", H - 34, mx, my);
    }

    private void sideButton(GuiGraphics g, String label, int y, int mx, int my) {
        float hover = ease(label, inside(mx, my, 12, y, SIDE - 22, 20));
        Gfx.card(g, 12, y, SIDE - 22, 20, 6, mix(hover, 0xFF1C1833, 0xFF2B2550), RIM);
        Gfx.text(g, label, 12 + (SIDE - 22 - Gfx.width(label)) / 2, y + 6, TEXT);
    }

    private void card(GuiGraphics g, Card c, int y, int mx, int my) {
        Module m = c.module;
        int accent = Theme.accent(0);
        float hover = ease("card" + m.name, inside(mx, my, c.x, y, CARD, HEAD));
        float on = ease(m, m.on);
        int fill = mix(on, mix(hover, CARD_BG, 0xFF201C38), mix(0.16F + 0.07F * hover, CARD_BG, accent));
        Gfx.card(g, c.x, y, CARD, c.h, 7, fill, m == open ? accent : mix(on, RIM, Theme.alpha(accent, 0.45F)));
        Gfx.text(g, Gfx.fit(Gfx.Font.UI, m.name, CARD - 46), c.x + 10, y + 7, mix(on, 0xFFC9C5E0, 0xFFFFFFFF));
        String info = binding == m ? "Press a key (Delete clears)" : m.info;
        Gfx.draw(g, Gfx.Font.SMALL, Gfx.fit(Gfx.Font.SMALL, info, CARD - 46), c.x + 10, y + 20,
                binding == m ? accent : MUTED);
        toggle(g, c.x + CARD - 32, y + 11, on);

        if (m != open) return;
        g.fill(c.x + 10, y + HEAD, c.x + CARD - 10, y + HEAD + 1, 0x22FFFFFF);
        int row = y + HEAD + 3;
        for (Setting s : m.settings) {
            Gfx.text(g, s.name, c.x + 10, row + 4, MUTED);
            int right = c.x + CARD - 10;
            switch (s.type) {
                case TOGGLE -> toggle(g, right - 22, row + 3, ease(s, s.value > 0.5F));
                case MODE -> {
                    String t = "<  " + s.text() + "  >";
                    int w = Gfx.width(t) + 10;
                    Gfx.round(g, right - w, row + 2, w, 13, 6, 0x18FFFFFF);
                    Gfx.text(g, t, right - w + 5, row + 4, TEXT);
                }
                case SLIDER -> {
                    float f = (s.value - s.min) / (s.max - s.min);
                    String t = s.text();
                    Gfx.text(g, t, right - Gfx.width(t), row + 4, TEXT);
                    int bx = right - 90;
                    Gfx.round(g, bx, row + 7, 52, 3, 1, 0x30FFFFFF);
                    Gfx.round(g, bx, row + 7, Math.max(3, Math.round(52 * f)), 3, 1, accent);
                    Gfx.round(g, bx + Math.round(52 * f) - 4, row + 4, 9, 9, 4, 0xFFFFFFFF);
                }
                case COLOR -> {
                    int bx = right - 72;
                    for (int i = 0; i < 24; i++) {
                        g.fill(bx + i * 3, row + 6, bx + i * 3 + 3, row + 11,
                                Theme.color(s.min + i / 23F * (s.max - s.min), 0));
                    }
                    int knob = bx + Math.round((s.value - s.min) / (s.max - s.min) * 71);
                    Gfx.round(g, knob - 3, row + 4, 7, 9, 3, 0xFFFFFFFF);
                    Gfx.round(g, knob - 2, row + 5, 5, 7, 2, Theme.color(s.value, 0));
                }
            }
            row += ROW;
        }
        String key = m.key < 0 ? "None" : InputConstants.Type.KEYSYM.getOrCreate(m.key).getDisplayName().getString();
        Gfx.text(g, "Keybind", c.x + 10, row + 4, MUTED);
        Gfx.text(g, key, c.x + CARD - 10 - Gfx.width(key), row + 4, binding == m ? accent : TEXT);
    }

    private static void toggle(GuiGraphics g, int x, int y, float on) {
        Gfx.round(g, x, y, 22, 12, 6, mix(on, 0xFF2E2A48, Theme.accent(0)));
        g.pose().pushMatrix(); // the knob slides between the two ends
        g.pose().translate(x + 2 + 10 * on, y + 2);
        Gfx.round(g, 0, 0, 8, 8, 4, mix(on, 0xFF9A95BC, 0xFFFFFFFF));
        g.pose().popMatrix();
    }

    // ---------------------------------------------------------------- input

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void click() {
        if (Modules.on("Menu Sounds")) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.2F));
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        double mx = (event.x() - left) / scale;
        double my = (event.y() - top) / scale;
        int button = event.button();
        binding = null;

        int y = 44;
        for (String c : Modules.CATEGORIES) {
            if (inside(mx, my, 12, y, SIDE - 22, 22)) {
                category = c;
                search = "";
                scroll = 0;
                click();
                return true;
            }
            y += 24;
        }
        if (inside(mx, my, 12, H - 58, SIDE - 22, 20)) {
            click();
            minecraft.setScreen(new HudEditor());
            return true;
        }
        if (inside(mx, my, 12, H - 34, SIDE - 22, 20)) {
            onClose();
            return true;
        }
        if (!inside(mx, my, SIDE, TOP - 2, W - SIDE, H - FOOT - TOP + 2)) return true;

        for (Card c : cards()) {
            int cy = c.y - (int) scroll;
            if (!inside(mx, my, c.x, cy, CARD, c.h)) continue;
            Module m = c.module;
            if (my < cy + HEAD) {
                if (button == 0) {
                    m.on = !m.on;
                    Hud.notify(m);
                } else {
                    open = open == m ? null : m;
                }
                click();
                return true;
            }
            int row = (int) (my - cy - HEAD - 3) / ROW;
            if (row >= 0 && row < m.settings.size()) {
                Setting s = m.settings.get(row);
                switch (s.type) {
                    case TOGGLE -> s.value = s.value > 0.5F ? 0 : 1;
                    case MODE -> s.value = Math.floorMod((int) s.value + (button == 0 ? 1 : -1), s.options.length);
                    case SLIDER, COLOR -> {
                        if (button != 0) {
                            s.value = s.initial; // right click resets
                        } else {
                            dragging = s;
                            dragX = c.x + CARD - 10 - (s.type == Setting.Type.SLIDER ? 90 : 72);
                            dragW = s.type == Setting.Type.SLIDER ? 52 : 72;
                            drag(mx);
                        }
                    }
                }
                click();
            } else if (row == m.settings.size()) {
                binding = m;
                click();
            }
            return true;
        }
        return true;
    }

    private void drag(double mx) {
        float f = Mth.clamp((float) (mx - dragX) / dragW, 0, 1);
        dragging.set(dragging.min + f * (dragging.max - dragging.min));
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging != null) drag((event.x() - left) / scale);
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = null;
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        scroll = Mth.clamp(scroll - (float) vertical * 22, 0, maxScroll());
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (binding != null) {
            if (key == InputConstants.KEY_DELETE || key == InputConstants.KEY_BACKSPACE) binding.key = -1;
            else if (key != InputConstants.KEY_ESCAPE) binding.key = key;
            binding = null;
            return true;
        }
        if (key == InputConstants.KEY_BACKSPACE && !search.isEmpty()) {
            search = search.substring(0, search.length() - 1);
            scroll = 0;
            return true;
        }
        if (key == InputConstants.KEY_RSHIFT) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        String typed = event.codepointAsString();
        if (binding == null && search.length() < 20 && event.isAllowedChatCharacter()) {
            search += typed;
            scroll = 0;
        }
        return true;
    }

    @Override
    public void removed() {
        Modules.save();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
