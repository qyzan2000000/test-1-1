package dev.visualclient;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** Drag HUD elements around; scroll over one to resize it; right click to reset its size. */
final class HudEditor extends Screen {
    private Module held;
    private double grabX, grabY;

    HudEditor() {
        super(Component.literal("HUD editor"));
    }

    private Module at(double mx, double my) {
        Module found = null;
        for (Module m : Modules.all()) {
            int[] b = Hud.BOUNDS.get(m);
            if (!m.hud || !m.on || b == null) continue;
            float s = m.get("Scale");
            if (mx >= b[2] && mx < b[2] + b[0] * s && my >= b[3] && my < b[3] + b[1] * s) found = m;
        }
        return found;
    }

    @Override
    public void added() {
        Hud.editing = true;
    }

    @Override
    public void removed() {
        Hud.editing = false;
        Modules.save();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0x50000000);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        for (Module m : Modules.all()) {
            int[] b = Hud.BOUNDS.get(m);
            if (!m.hud || !m.on || b == null) continue;
            float s = m.get("Scale");
            int w = Math.round(b[0] * s);
            int h = Math.round(b[1] * s);
            int c = Theme.alpha(Theme.accent(0), m == at(mouseX, mouseY) ? 1 : 0.5F);
            g.fill(b[2] - 1, b[3] - 1, b[2] + w + 1, b[3], c);
            g.fill(b[2] - 1, b[3] + h, b[2] + w + 1, b[3] + h + 1, c);
            g.fill(b[2] - 1, b[3], b[2], b[3] + h, c);
            g.fill(b[2] + w, b[3], b[2] + w + 1, b[3] + h, c);
        }
        String help = "Drag to move  |  Scroll to resize  |  Esc when done";
        Gfx.shadowText(g, help, (width - Gfx.width(help)) / 2, height / 2 - 30, 0xFFFFFFFF);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        Module m = at(event.x(), event.y());
        if (m != null && event.button() == 0) {
            held = m;
            grabX = event.x() - Hud.BOUNDS.get(m)[2];
            grabY = event.y() - Hud.BOUNDS.get(m)[3];
        } else if (m != null) {
            m.setting("Scale").set(1);
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (held != null) {
            int[] b = Hud.BOUNDS.get(held);
            float s = held.get("Scale");
            held.x = Mth.clamp((float) ((event.x() - grabX) / Math.max(1, width - b[0] * s)), 0, 1);
            held.y = Mth.clamp((float) ((event.y() - grabY) / Math.max(1, height - b[1] * s)), 0, 1);
        }
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        held = null;
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        Module m = at(x, y);
        if (m != null) m.setting("Scale").set(m.get("Scale") + (float) vertical * 0.1F);
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
