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
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Left click toggles a feature, right click opens its settings. */
final class ClickGui extends Screen {
    private static final int W = 476, H = 270, SIDE = 104, CARD = 176, ROW = 16;
    private static final int TEXT = 0xFFF0EEFF, MUTED = 0xFF8E89B0, CARD_BG = 0xFF151226, RIM = 0xFF282340;

    private static String category = "HUD";
    private static Module open;
    private static float scroll;
    private String search = "";
    private Module binding;
    private Setting dragging;
    private int dragX, dragW;

    private float scale = 1;
    private int left, top;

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
        return m == open ? 30 + (m.settings.size() + 1) * ROW + 4 : 30;
    }

    /** Two columns; each card goes to the shorter one. */
    private List<Card> cards() {
        List<Card> out = new ArrayList<>();
        int[] y = {0, 0};
        for (Module m : shown()) {
            int col = y[1] < y[0] ? 1 : 0;
            out.add(new Card(m, SIDE + 8 + col * (CARD + 8), 36 + y[col], height(m)));
            y[col] += height(m) + 6;
        }
        return out;
    }

    private float maxScroll() {
        int bottom = 0;
        for (Card c : cards()) bottom = Math.max(bottom, c.y + c.h);
        return Math.max(0, bottom - (H - 16));
    }

    // ---------------------------------------------------------------- drawing

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Module dim = Modules.get("Menu Dim");
        if (dim.on) g.fill(0, 0, width, height, Theme.alpha(0x05040C, dim.get("Strength")));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        scale = Math.min(1, Math.min((width - 8F) / W, (height - 8F) / H));
        left = Math.round((width - W * scale) / 2);
        top = Math.round((height - H * scale) / 2);
        int mx = (int) ((mouseX - left) / scale);
        int my = (int) ((mouseY - top) / scale);
        int accent = Theme.accent(0);

        g.pose().pushMatrix();
        g.pose().translate(left, top);
        g.pose().scale(scale, scale);

        for (int i = 4; i > 0; i--) Gfx.round(g, -i, -i, W + i * 2, H + i * 2, 12 + i, Theme.alpha(accent, 0.07F));
        Gfx.card(g, 0, 0, W, H, 12, 0xF50D0B18, Theme.alpha(accent, 0.75F));

        sidebar(g, mx, my);

        // top bar
        Gfx.card(g, SIDE + 8, 8, 176, 20, 6, CARD_BG, RIM);
        Gfx.text(g, search.isEmpty() ? category : "Search results", SIDE + 18, 14, TEXT);
        Gfx.card(g, SIDE + 192, 8, 176, 20, 6, CARD_BG, search.isEmpty() ? RIM : accent);
        Gfx.text(g, search.isEmpty() ? "Type to search..." : search + "_", SIDE + 202, 14, search.isEmpty() ? MUTED : TEXT);

        scroll = Mth.clamp(scroll, 0, maxScroll());
        g.enableScissor(SIDE + 4, 34, W - 4, H - 16);
        for (Card c : cards()) card(g, c, c.y - (int) scroll, mx, my);
        g.disableScissor();

        long active = Modules.all().stream().filter(m -> m.on).count();
        Gfx.text(g, active + " active  |  " + Modules.all().size() + " features", SIDE + 10, H - 12, MUTED);
        String hint = "Left: toggle   Right: customize";
        Gfx.text(g, hint, W - 10 - Gfx.width(hint), H - 12, MUTED);
        g.pose().popMatrix();
    }

    private void sidebar(GuiGraphics g, int mx, int my) {
        int accent = Theme.accent(0);
        Gfx.card(g, 6, 6, SIDE - 8, H - 12, 9, 0xFF121021, RIM);
        Gfx.round(g, 14, 13, 14, 14, 7, accent);
        Gfx.round(g, 18, 17, 6, 6, 3, 0xFF121021);
        Gfx.text(g, "VISUAL", 33, 16, TEXT);
        int y = 38;
        for (String c : Modules.CATEGORIES) {
            boolean selected = search.isEmpty() && c.equals(category);
            if (selected || inside(mx, my, 10, y, SIDE - 16, 18)) {
                Gfx.round(g, 10, y, SIDE - 16, 18, 5, selected ? 0xFF241F3D : 0xFF1A1730);
            }
            if (selected) g.fill(10, y + 4, 12, y + 14, accent);
            Gfx.text(g, c, 20, y + 5, selected ? TEXT : MUTED);
            String n = Long.toString(Modules.all().stream().filter(m -> m.category.equals(c) && m.on).count());
            Gfx.text(g, n, SIDE - 14 - Gfx.width(n), y + 5, accent);
            y += 21;
        }
        g.fill(16, y + 4, SIDE - 10, y + 5, RIM);
        sideButton(g, "Edit HUD", y + 12, mx, my);
        sideButton(g, "Close", y + 33, mx, my);
        Gfx.text(g, minecraft.getUser().getName(), 16, H - 22, MUTED);
    }

    private static void sideButton(GuiGraphics g, String label, int y, int mx, int my) {
        Gfx.card(g, 10, y, SIDE - 16, 18, 5, inside(mx, my, 10, y, SIDE - 16, 18) ? 0xFF241F3D : 0xFF161329, RIM);
        Gfx.text(g, label, 20, y + 5, TEXT);
    }

    private void card(GuiGraphics g, Card c, int y, int mx, int my) {
        Module m = c.module;
        int accent = Theme.accent(0);
        boolean hover = inside(mx, my, c.x, y, CARD, 30);
        Gfx.card(g, c.x, y, CARD, c.h, 7, hover ? 0xFF1B1730 : CARD_BG, m == open ? accent : RIM);
        Gfx.text(g, m.name, c.x + 9, y + 6, m.on ? TEXT : MUTED);
        g.pose().pushMatrix(); // description in small print
        g.pose().translate(c.x + 9, y + 18);
        g.pose().scale(0.7F, 0.7F);
        Gfx.text(g, binding == m ? "Press a key (Delete clears)" : m.info, 0, 0, binding == m ? accent : MUTED);
        g.pose().popMatrix();
        toggle(g, c.x + CARD - 31, y + 9, m.on);

        if (m != open) return;
        g.fill(c.x + 8, y + 30, c.x + CARD - 8, y + 31, RIM);
        int row = y + 33;
        for (Setting s : m.settings) {
            Gfx.text(g, s.name, c.x + 9, row + 4, MUTED);
            int right = c.x + CARD - 9;
            switch (s.type) {
                case TOGGLE -> toggle(g, right - 22, row + 3, s.value > 0.5F);
                case MODE -> {
                    String t = "< " + s.text() + " >";
                    Gfx.text(g, t, right - Gfx.width(t), row + 4, TEXT);
                }
                case SLIDER -> {
                    float f = (s.value - s.min) / (s.max - s.min);
                    String t = s.text();
                    Gfx.text(g, t, right - Gfx.width(t), row + 4, TEXT);
                    int bx = right - 86;
                    Gfx.round(g, bx, row + 6, 48, 4, 2, 0xFF2A2740);
                    Gfx.round(g, bx, row + 6, Math.max(4, Math.round(48 * f)), 4, 2, accent);
                    Gfx.round(g, bx + Math.round(48 * f) - 3, row + 4, 7, 8, 3, TEXT);
                }
                case COLOR -> {
                    int bx = right - 72;
                    for (int i = 0; i < 72; i++) {
                        g.fill(bx + i, row + 5, bx + i + 1, row + 11, Theme.color(s.min + i / 71F * (s.max - s.min), 0));
                    }
                    int knob = bx + Math.round((s.value - s.min) / (s.max - s.min) * 71);
                    g.fill(knob - 1, row + 3, knob + 2, row + 13, TEXT);
                }
            }
            row += ROW;
        }
        String key = m.key < 0 ? "None" : InputConstants.Type.KEYSYM.getOrCreate(m.key).getDisplayName().getString();
        Gfx.text(g, "Keybind", c.x + 9, row + 4, MUTED);
        Gfx.text(g, key, c.x + CARD - 9 - Gfx.width(key), row + 4, binding == m ? accent : TEXT);
    }

    private static void toggle(GuiGraphics g, int x, int y, boolean on) {
        Gfx.round(g, x, y, 22, 11, 5, on ? Theme.accent(0) : 0xFF2A2740);
        Gfx.round(g, on ? x + 12 : x + 1, y + 1, 9, 9, 4, on ? 0xFFFFFFFF : 0xFF8E89B0);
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

        int y = 38;
        for (String c : Modules.CATEGORIES) {
            if (inside(mx, my, 10, y, SIDE - 16, 18)) {
                category = c;
                search = "";
                scroll = 0;
                click();
                return true;
            }
            y += 21;
        }
        if (inside(mx, my, 10, y + 12, SIDE - 16, 18)) {
            click();
            minecraft.setScreen(new HudEditor());
            return true;
        }
        if (inside(mx, my, 10, y + 33, SIDE - 16, 18)) {
            onClose();
            return true;
        }
        if (!inside(mx, my, SIDE, 34, W - SIDE, H - 50)) return true;

        for (Card c : cards()) {
            int cy = c.y - (int) scroll;
            if (!inside(mx, my, c.x, cy, CARD, c.h)) continue;
            Module m = c.module;
            if (my < cy + 30) {
                if (button == 0) {
                    m.on = !m.on;
                    Hud.notify(m);
                } else {
                    open = open == m ? null : m;
                }
                click();
                return true;
            }
            int row = (int) (my - cy - 33) / ROW;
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
                            dragX = c.x + CARD - 9 - (s.type == Setting.Type.SLIDER ? 86 : 72);
                            dragW = s.type == Setting.Type.SLIDER ? 48 : 72;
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
