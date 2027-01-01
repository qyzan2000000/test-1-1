package dev.visualclient;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class Hud {
    // Each theme is a pair of colors that the accents fade between
    static final int[][] COLORS = {
            {0xFF8A5CFF, 0xFF4FD8FF}, {0xFFFF5FA2, 0xFF8A5CFF}, {0xFF4DFFB0, 0xFF4FD8FF},
            {0xFFFF4D4D, 0xFFFFAA33}, {0xFFFFFFFF, 0xFF8890A8}};
    static final String[] COLOR_NAMES = {"Violet ice", "Candy", "Mint", "Ember", "Mono"};
    private static final int PANEL = 0xB00D0E14;

    private static final ArrayDeque<Long> leftClicks = new ArrayDeque<>();
    private static final ArrayDeque<Long> rightClicks = new ArrayDeque<>();
    private static boolean leftWasDown;
    private static boolean rightWasDown;

    /** Animated accent; offset shifts the wave along a list. */
    private static int color(int offset) {
        int[] pair = COLORS[Math.floorMod(VisualClient.config.color, COLORS.length)];
        float t = (Mth.sin((System.currentTimeMillis() % 3000) / 3000F * Mth.TWO_PI + offset * 0.4F) + 1) / 2;
        return ARGB.srgbLerp(t, pair[0], pair[1]);
    }

    private static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x + 1, y, x + w - 1, y + h, PANEL);
        g.fill(x, y + 1, x + 1, y + h - 1, PANEL);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, PANEL);
    }

    static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getDebugOverlay().showDebugScreen()) return;
        Config c = VisualClient.config;

        // Count clicks every frame so CPS stays accurate
        long now = System.currentTimeMillis();
        boolean left = mc.options.keyAttack.isDown();
        boolean right = mc.options.keyUse.isDown();
        if (left && !leftWasDown) leftClicks.add(now);
        if (right && !rightWasDown) rightClicks.add(now);
        leftWasDown = left;
        rightWasDown = right;
        while (!leftClicks.isEmpty() && now - leftClicks.peek() > 1000) leftClicks.poll();
        while (!rightClicks.isEmpty() && now - rightClicks.peek() > 1000) rightClicks.poll();

        PlayerInfo info = mc.player.connection.getPlayerInfo(mc.player.getUUID());
        String mark = "VISUAL";
        String stats = "  " + mc.getFps() + " fps" + (info == null ? "" : "  " + info.getLatency() + " ms");
        int markWidth = mc.font.width(mark);
        int w = markWidth + mc.font.width(stats) + 12;
        panel(g, 4, 4, w, 17);
        g.fillGradient(5, 4, 3 + w, 6, color(0), color(0));
        g.drawString(mc.font, mark, 10, 9, color(0), true);
        g.drawString(mc.font, stats, 10 + markWidth, 9, 0xFFE8E8F0, true);

        long played = (System.currentTimeMillis() - VisualClient.STARTED) / 1000;
        String clock = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
                + String.format(Locale.ROOT, "  session %d:%02d", played / 3600, played / 60 % 60);
        g.drawString(mc.font, clock, w + 10, 9, 0xFFB8BCCF, true);

        if (c.lowHealth && !mc.player.isCreative() && !mc.player.isSpectator()
                && mc.player.getHealth() <= 6) {
            lowHealth(g);
        }

        int y = 25;
        if (c.info) {
            String xyz = String.format(Locale.ROOT, "XYZ %.0f %.0f %.0f  %s", mc.player.getX(),
                    mc.player.getY(), mc.player.getZ(), mc.player.getDirection().getName());
            panel(g, 4, y, mc.font.width(xyz) + 12, 15);
            g.drawString(mc.font, xyz, 10, y + 4, 0xFFE8E8F0, true);
            y += 19;
        }

        if (c.moduleList) moduleList(g, mc, c);
        if (c.targetHud) target(g, mc);
        hitMarker(g);

        if (c.potions) y = potions(g, mc, y);

        if (c.keystrokes) {
            int x = 4;
            int top = y + 4;
            key(g, mc, mc.options.keyUp, "W", x + 22, top, 20);
            key(g, mc, mc.options.keyLeft, "A", x, top + 22, 20);
            key(g, mc, mc.options.keyDown, "S", x + 22, top + 22, 20);
            key(g, mc, mc.options.keyRight, "D", x + 44, top + 22, 20);
            key(g, mc, mc.options.keyAttack, "L " + leftClicks.size(), x, top + 44, 31);
            key(g, mc, mc.options.keyUse, "R " + rightClicks.size(), x + 33, top + 44, 31);
            key(g, mc, mc.options.keyJump, "SPACE", x, top + 66, 64);
        }

        if (c.armor) {
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            int ay = g.guiHeight() / 2 - 36;
            for (EquipmentSlot slot : slots) {
                ItemStack stack = mc.player.getItemBySlot(slot);
                if (!stack.isEmpty()) {
                    int ax = g.guiWidth() - 22;
                    g.renderItem(stack, ax, ay);
                    g.renderItemDecorations(mc.font, stack, ax, ay);
                }
                ay += 18;
            }
        }
    }

    /** Pulsing red edges at three hearts or fewer. */
    private static void lowHealth(GuiGraphics g) {
        float pulse = (Mth.sin((System.currentTimeMillis() % 900) / 900F * Mth.TWO_PI) + 1) / 2;
        int alpha = 40 + (int) (60 * pulse);
        int w = g.guiWidth();
        int h = g.guiHeight();
        for (int i = 0; i < 8; i++) {
            int col = ARGB.color(alpha * (8 - i) / 8, 220, 20, 40);
            g.fill(i * 3, 0, i * 3 + 3, h, col);
            g.fill(w - i * 3 - 3, 0, w - i * 3, h, col);
        }
    }

    private static int potions(GuiGraphics g, Minecraft mc, int y) {
        for (MobEffectInstance effect : mc.player.getActiveEffects()) {
            if (!effect.showIcon()) continue; // also hides our fullbright effect
            int seconds = effect.getDuration() / 20;
            String time = effect.isInfiniteDuration() ? "inf"
                    : String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
            String text = effect.getEffect().value().getDisplayName().getString()
                    + (effect.getAmplifier() > 0 ? " " + (effect.getAmplifier() + 1) : "") + "  " + time;
            panel(g, 4, y, mc.font.width(text) + 12, 13);
            g.drawString(mc.font, text, 10, y + 3, 0xFFE8E8F0, true);
            y += 15;
        }
        return y;
    }

    private static void moduleList(GuiGraphics g, Minecraft mc, Config c) {
        List<String> on = new ArrayList<>();
        if (c.fullbright) on.add("Fullbright");
        if (c.crosshair) on.add("Crosshair");
        if (c.hitParticles) on.add("Hit Particles");
        if (c.clearWeather) on.add("Clear Weather");
        if (c.targetHud) on.add("Target HUD");
        if (c.potions) on.add("Potion HUD");
        if (c.lowHealth) on.add("Low Health");
        if (c.jumpCircles) on.add("Jump Circles");
        if (c.trail) on.add("Trail");
        if (c.keystrokes) on.add("Keystrokes");
        if (c.armor) on.add("Armor HUD");
        if (c.sky > 0) on.add("Sky: " + Sky.SKIES[Math.floorMod(c.sky, Sky.SKIES.length)]);
        if (c.fog > 0) on.add("Fog: " + Sky.FOGS[Math.floorMod(c.fog, Sky.FOGS.length)]);
        if (c.knife > 0) on.add("Knife: " + Knife.NAMES[Math.floorMod(c.knife, Knife.NAMES.length)]);
        on.sort(Comparator.comparingInt((String s) -> mc.font.width(s)).reversed());

        // Stay below the vanilla status effect icons
        int y = mc.player.getActiveEffects().stream().anyMatch(e -> e.showIcon()) ? 54 : 4;
        int i = 0;
        for (String name : on) {
            int x = g.guiWidth() - mc.font.width(name) - 8;
            g.fill(x, y, g.guiWidth() - 2, y + 11, PANEL);
            g.fill(g.guiWidth() - 2, y, g.guiWidth(), y + 11, color(i));
            g.drawString(mc.font, name, x + 3, y + 2, color(i), true);
            y += 11;
            i++;
        }
    }

    private static void target(GuiGraphics g, Minecraft mc) {
        // Only what your crosshair is already on, at normal reach
        if (!(mc.crosshairPickEntity instanceof LivingEntity target) || target.isInvisible()) return;
        float fraction = Mth.clamp(target.getHealth() / target.getMaxHealth(), 0, 1);
        int x = g.guiWidth() / 2 + 14;
        int y = g.guiHeight() / 2 + 14;
        panel(g, x, y, 120, 34);
        g.drawString(mc.font, target.getName(), x + 7, y + 6, 0xFFFFFFFF, true);
        g.drawString(mc.font, String.format(Locale.ROOT, "%.1f HP", target.getHealth()), x + 7, y + 17, 0xFFB8BCCF, true);
        g.fill(x + 7, y + 28, x + 113, y + 30, 0xFF2A2C38);
        g.fill(x + 7, y + 28, x + 7 + (int) (106 * fraction), y + 30, color(0));
    }

    private static void hitMarker(GuiGraphics g) {
        if (System.currentTimeMillis() - VisualClient.lastHit > 180) return;
        int x = g.guiWidth() / 2;
        int y = g.guiHeight() / 2;
        for (int i = 4; i < 8; i++) {
            g.fill(x - i, y - i, x - i + 1, y - i + 1, 0xFFFFFFFF);
            g.fill(x + i, y - i, x + i + 1, y - i + 1, 0xFFFFFFFF);
            g.fill(x - i, y + i, x - i + 1, y + i + 1, 0xFFFFFFFF);
            g.fill(x + i, y + i, x + i + 1, y + i + 1, 0xFFFFFFFF);
        }
    }

    private static void key(GuiGraphics g, Minecraft mc, KeyMapping key, String label, int x, int y, int w) {
        boolean down = key.isDown();
        g.fill(x, y, x + w, y + 20, down ? color(0) : PANEL);
        int tx = x + (w - mc.font.width(label)) / 2;
        g.drawString(mc.font, label, tx, y + 6, down ? 0xFF0D0E14 : 0xFFE8E8F0, false);
    }

    static void crosshair(GuiGraphics g) {
        int x = g.guiWidth() / 2;
        int y = g.guiHeight() / 2;
        int col = color(0);
        g.fill(x - 6, y, x - 2, y + 1, col);
        g.fill(x + 3, y, x + 7, y + 1, col);
        g.fill(x, y - 6, x + 1, y - 2, col);
        g.fill(x, y + 3, x + 1, y + 7, col);
        g.fill(x, y, x + 1, y + 1, col);
    }
}
