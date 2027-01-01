package dev.visualclient;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class Hud {
    /** Draws an element at 0,0. */
    interface Painter {
        void paint(GuiGraphics g, Module m, boolean editing);
    }

    /** Size of each element, noted while drawing so the editor can grab them. */
    static final Map<Module, int[]> BOUNDS = new HashMap<>();
    static boolean editing;

    private static final int PANEL = 0xC00E0C1A;
    private static final ArrayDeque<Long> leftClicks = new ArrayDeque<>();
    private static final ArrayDeque<Long> rightClicks = new ArrayDeque<>();
    private static final ArrayDeque<String[]> NOTES = new ArrayDeque<>();
    private static boolean leftWasDown, rightWasDown;

    static void notify(Module m) {
        if (!Modules.on("Notifications")) return;
        NOTES.add(new String[]{m.name + (m.on ? " enabled" : " disabled"), Long.toString(System.currentTimeMillis())});
        while (NOTES.size() > 5) NOTES.poll();
    }

    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    // ---------------------------------------------------------------- frame

    static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = mc();
        if (mc.player == null || mc.level == null || mc.getDebugOverlay().showDebugScreen()) return;
        countClicks(mc);
        overlays(g, mc);
        for (Module m : Modules.all()) {
            if (m.hud && m.on) element(g, m);
        }
        hitMarker(g);
        notes(g);
    }

    private static void element(GuiGraphics g, Module m) {
        float scale = m.get("Scale");
        int[] size = BOUNDS.computeIfAbsent(m, k -> new int[]{40, 14, 0, 0});
        int w = Math.round(size[0] * scale);
        int h = Math.round(size[1] * scale);
        // x and y place the element within the free space, so it never leaves the screen
        int px = Math.round(Mth.clamp(m.x, 0, 1) * Math.max(0, g.guiWidth() - w));
        int py = Math.round(Mth.clamp(m.y, 0, 1) * Math.max(0, g.guiHeight() - h));
        size[2] = px;
        size[3] = py;
        g.pose().pushMatrix();
        g.pose().translate(px, py);
        g.pose().scale(scale, scale);
        if (m.painter != null) m.painter.paint(g, m, editing);
        else readout(g, m, m.text.get());
        g.pose().popMatrix();
    }

    private static void size(Module m, int w, int h) {
        int[] size = BOUNDS.get(m);
        size[0] = w;
        size[1] = h;
    }

    private static void panel(GuiGraphics g, Module m, int w, int h) {
        if (m.flag("Background")) Gfx.round(g, 0, 0, w, h, 4, PANEL);
        size(m, w, h);
    }

    private static void readout(GuiGraphics g, Module m, String value) {
        if (value == null) {
            if (!editing) return;
            value = "-";
        }
        String label = m.name + "  ";
        int w = Gfx.width(label) + Gfx.width(value) + 12;
        panel(g, m, w, 15);
        g.drawString(mc().font, label, 6, 4, m.color(), true);
        g.drawString(mc().font, value, 6 + Gfx.width(label), 4, 0xFFF0EEFF, true);
    }

    private static void countClicks(Minecraft mc) {
        long now = System.currentTimeMillis();
        boolean left = mc.options.keyAttack.isDown();
        boolean right = mc.options.keyUse.isDown();
        if (left && !leftWasDown) leftClicks.add(now);
        if (right && !rightWasDown) rightClicks.add(now);
        leftWasDown = left;
        rightWasDown = right;
        while (!leftClicks.isEmpty() && now - leftClicks.peek() > 1000) leftClicks.poll();
        while (!rightClicks.isEmpty() && now - rightClicks.peek() > 1000) rightClicks.poll();
    }

    // ---------------------------------------------------------------- element contents

    private static String fmt(String pattern, Object... args) {
        return String.format(Locale.ROOT, pattern, args);
    }

    private static int count(LocalPlayer p, java.util.function.Predicate<ItemStack> wanted) {
        int total = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (wanted.test(s)) total += s.getCount();
        }
        return total;
    }

    private static void text(String name, java.util.function.Supplier<String> value) {
        Modules.get(name).text = value;
    }

    static void init() {
        Modules.get("Watermark").painter = (g, m, edit) -> {
            String brand = "VISUAL";
            String rest = "  |  " + mc().getUser().getName() + "  |  " + mc().getFps() + " fps";
            int w = Gfx.width(brand) + Gfx.width(rest) + 16;
            panel(g, m, w, 19);
            g.fill(6, 17, w - 6, 18, m.color());
            g.drawString(mc().font, brand, 8, 6, m.color(), true);
            g.drawString(mc().font, rest, 8 + Gfx.width(brand), 6, 0xFFF0EEFF, true);
        };
        text("FPS", () -> Integer.toString(mc().getFps()));
        text("Ping", () -> {
            PlayerInfo info = mc().player.connection.getPlayerInfo(mc().player.getUUID());
            return info == null ? null : info.getLatency() + " ms";
        });
        text("Coordinates", () -> {
            LocalPlayer p = mc().player;
            return Modules.get("Coordinates").flag("Decimals")
                    ? fmt("%.2f %.2f %.2f", p.getX(), p.getY(), p.getZ())
                    : fmt("%d %d %d", p.getBlockX(), p.getBlockY(), p.getBlockZ());
        });
        text("Nether Coords", () -> {
            LocalPlayer p = mc().player;
            boolean nether = mc().level.dimension() == Level.NETHER;
            double k = nether ? 8 : 0.125;
            return (nether ? "Overworld " : "Nether ") + fmt("%.0f %.0f", p.getX() * k, p.getZ() * k);
        });
        text("Direction", () -> mc().player.getDirection().getName());
        text("Rotation", () -> fmt("%.1f / %.1f", Mth.wrapDegrees(mc().player.getYRot()), mc().player.getXRot()));
        text("Speed", () -> {
            LocalPlayer p = mc().player;
            return fmt("%.2f b/s", Math.hypot(p.getX() - p.xOld, p.getZ() - p.zOld) * 20);
        });
        text("Clock", () -> {
            Module m = Modules.get("Clock");
            String pattern = (m.flag("24 hour") ? "HH:mm" : "h:mm") + (m.flag("Seconds") ? ":ss" : "")
                    + (m.flag("24 hour") ? "" : " a");
            return LocalTime.now().format(DateTimeFormatter.ofPattern(pattern, Locale.ROOT));
        });
        text("Session", () -> {
            long s = (System.currentTimeMillis() - VisualClient.STARTED) / 1000;
            return fmt("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60);
        });
        text("Memory", () -> {
            Runtime r = Runtime.getRuntime();
            return (r.totalMemory() - r.freeMemory()) / 1048576 + " / " + r.maxMemory() / 1048576 + " MB";
        });
        text("Biome", () -> mc().level.getBiome(mc().player.blockPosition()).unwrapKey()
                .map(k -> k.identifier().getPath().replace('_', ' ')).orElse(null));
        text("Light Level", () -> {
            BlockPos pos = mc().player.blockPosition();
            return Integer.toString(mc().level.getMaxLocalRawBrightness(pos));
        });
        text("Day Counter", () -> Long.toString(mc().level.getDayTime() / 24000));
        text("Server", () -> {
            ServerData server = mc().getCurrentServer();
            return server == null ? "Singleplayer" : server.ip;
        });
        text("CPS", () -> leftClicks.size() + " | " + rightClicks.size());
        text("Combo", () -> VisualClient.combo > 0 ? "x" + VisualClient.combo : null);
        text("Health", () -> fmt("%.1f", mc().player.getHealth() + mc().player.getAbsorptionAmount()));
        text("Food", () -> mc().player.getFoodData().getFoodLevel() + fmt(" (%.1f)", mc().player.getFoodData().getSaturationLevel()));
        text("XP Level", () -> Integer.toString(mc().player.experienceLevel));
        text("Held Item", () -> {
            ItemStack s = mc().player.getMainHandItem();
            if (s.isEmpty()) return null;
            String name = s.getHoverName().getString();
            return s.isDamageableItem() ? name + " " + (s.getMaxDamage() - s.getDamageValue()) : name;
        });
        text("Totems", () -> Integer.toString(count(mc().player, s -> s.is(Items.TOTEM_OF_UNDYING))));
        text("Arrows", () -> Integer.toString(count(mc().player, s -> s.is(Items.ARROW)
                || s.is(Items.SPECTRAL_ARROW) || s.is(Items.TIPPED_ARROW))));
        text("Blocks", () -> mc().player.getMainHandItem().getItem() instanceof BlockItem
                ? Integer.toString(mc().player.getMainHandItem().getCount()) : null);
        text("Durability Alert", () -> {
            ItemStack s = mc().player.getMainHandItem();
            if (!s.isDamageableItem()) return null;
            float left = 100F * (s.getMaxDamage() - s.getDamageValue()) / s.getMaxDamage();
            return left <= Modules.get("Durability Alert").get("Percent") ? fmt("%.0f%% left!", left) : null;
        });

        Modules.get("Keystrokes").painter = (g, m, edit) -> {
            Minecraft mc = mc();
            key(g, m, mc.options.keyUp, "W", 22, 0, 20);
            key(g, m, mc.options.keyLeft, "A", 0, 22, 20);
            key(g, m, mc.options.keyDown, "S", 22, 22, 20);
            key(g, m, mc.options.keyRight, "D", 44, 22, 20);
            int y = 44;
            if (m.flag("Mouse")) {
                key(g, m, mc.options.keyAttack, "LMB", 0, y, 31);
                key(g, m, mc.options.keyUse, "RMB", 33, y, 31);
                y += 22;
            }
            if (m.flag("Space")) {
                key(g, m, mc.options.keyJump, "SPACE", 0, y, 64);
                y += 22;
            }
            size(m, 64, y - 2);
        };
        Modules.get("Armor HUD").painter = (g, m, edit) -> {
            boolean flat = m.flag("Horizontal");
            int w = flat ? 76 : 22;
            int h = flat ? 22 : 76;
            panel(g, m, w, h);
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            for (int i = 0; i < 4; i++) {
                ItemStack s = mc().player.getItemBySlot(slots[i]);
                if (s.isEmpty()) continue;
                int x = flat ? 3 + i * 18 : 3;
                int y = flat ? 3 : 3 + i * 18;
                g.renderItem(s, x, y);
                g.renderItemDecorations(mc().font, s, x, y);
            }
        };
        Modules.get("Inventory").painter = (g, m, edit) -> {
            panel(g, m, 168, 60);
            for (int i = 9; i < 36; i++) {
                ItemStack s = mc().player.getInventory().getItem(i);
                int x = 4 + (i % 9) * 18;
                int y = 4 + (i / 9 - 1) * 18;
                g.renderItem(s, x, y);
                g.renderItemDecorations(mc().font, s, x, y);
            }
        };
        Modules.get("Potions").painter = (g, m, edit) -> {
            int y = 0;
            int widest = 60;
            for (MobEffectInstance e : mc().player.getActiveEffects()) {
                if (!e.showIcon()) continue; // also hides the fullbright effect
                int s = e.getDuration() / 20;
                String t = e.getEffect().value().getDisplayName().getString()
                        + (e.getAmplifier() > 0 ? " " + (e.getAmplifier() + 1) : "") + "  "
                        + (e.isInfiniteDuration() ? "inf" : fmt("%d:%02d", s / 60, s % 60));
                int w = Gfx.width(t) + 12;
                if (m.flag("Background")) Gfx.round(g, 0, y, w, 14, 4, PANEL);
                g.drawString(mc().font, t, 6, y + 3, m.color(), true);
                widest = Math.max(widest, w);
                y += 16;
            }
            if (y == 0 && edit) {
                panel(g, m, 60, 14);
                Gfx.text(g, "Potions", 6, 3, m.color());
                return;
            }
            size(m, widest, Math.max(14, y - 2));
        };
        Modules.get("Compass").painter = (g, m, edit) -> {
            panel(g, m, 150, 20);
            float yaw = Mth.wrapDegrees(mc().player.getYRot());
            String[] names = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
            for (int i = 0; i < 8; i++) {
                float off = Mth.wrapDegrees(i * 45 - yaw);
                if (Math.abs(off) > 90) continue;
                int x = 75 + Math.round(off / 90 * 68);
                Gfx.text(g, names[i], x - Gfx.width(names[i]) / 2, 4, i % 2 == 0 ? 0xFFFFFFFF : 0xFF9A96B8);
                g.fill(x, 14, x + 1, 17, 0xFF9A96B8);
            }
            g.fill(75, 13, 76, 19, m.color());
        };
        Modules.get("Target HUD").painter = (g, m, edit) -> {
            LivingEntity t = mc().crosshairPickEntity instanceof LivingEntity e && !e.isInvisible() ? e : null;
            if (t == null && edit) t = mc().player;
            if (t == null) return;
            panel(g, m, 130, 38);
            g.drawString(mc().font, t.getName(), 8, 7, 0xFFFFFFFF, true);
            Gfx.text(g, fmt("%.1f HP", t.getHealth()), 8, 19, 0xFFB8B4D8);
            Gfx.round(g, 8, 31, 114, 3, 1, 0xFF2A2740);
            Gfx.round(g, 8, 31, (int) (114 * Mth.clamp(t.getHealth() / t.getMaxHealth(), 0, 1)), 3, 1, m.color());
        };
        Modules.get("Module List").painter = (g, m, edit) -> {
            List<String> names = new ArrayList<>();
            for (Module other : Modules.all()) {
                if (other.on && !other.hud && !other.category.equals("Client")) names.add(other.name);
            }
            names.sort(Comparator.comparingInt((String s) -> Gfx.width(s)).reversed());
            int widest = 60;
            for (String n : names) widest = Math.max(widest, Gfx.width(n) + 10);
            boolean right = m.x > 0.5F;
            int y = 0;
            for (String n : names) {
                int w = Gfx.width(n) + 10;
                int x = right ? widest - w : 0;
                int c = Theme.color(m.get("Color"), y / 11);
                if (m.flag("Background")) g.fill(x, y, x + w, y + 11, PANEL);
                if (m.flag("Side bar")) g.fill(right ? widest - 1 : 0, y, right ? widest : 1, y + 11, c);
                g.drawString(mc().font, n, x + 5, y + 2, c, true);
                y += 11;
            }
            size(m, widest, Math.max(11, y));
        };
    }

    private static void key(GuiGraphics g, Module m, KeyMapping key, String label, int x, int y, int w) {
        boolean down = key.isDown();
        if (down || m.flag("Background")) Gfx.round(g, x, y, w, 20, 4, down ? m.color() : PANEL);
        Gfx.text(g, label, x + (w - Gfx.width(label)) / 2, y + 6, down ? 0xFF0D0B18 : 0xFFF0EEFF);
    }

    // ---------------------------------------------------------------- screen effects

    private static void edges(GuiGraphics g, int rgb, float strength) {
        int w = g.guiWidth();
        int h = g.guiHeight();
        for (int i = 0; i < 12; i++) {
            int c = Theme.alpha(rgb, strength * (12 - i) * (12 - i) / 144F);
            g.fill(i * 4, 0, i * 4 + 4, h, c);
            g.fill(w - i * 4 - 4, 0, w - i * 4, h, c);
            g.fill(48, i * 3, w - 48, i * 3 + 3, c);
            g.fill(48, h - i * 3 - 3, w - 48, h - i * 3, c);
        }
    }

    private static void overlays(GuiGraphics g, Minecraft mc) {
        int w = g.guiWidth();
        int h = g.guiHeight();
        LocalPlayer p = mc.player;
        Module m = Modules.get("Screen Tint");
        if (m.on) g.fill(0, 0, w, h, Theme.alpha(m.color(), m.get("Strength")));
        m = Modules.get("Vignette");
        if (m.on) edges(g, 0, m.get("Strength"));
        m = Modules.get("Low Health");
        if (m.on && !p.isCreative() && !p.isSpectator() && p.getHealth() <= m.get("Hearts") * 2) {
            float pulse = (Mth.sin((System.currentTimeMillis() % 900) / 900F * Mth.TWO_PI) + 1) / 2;
            edges(g, 0xDC1428, m.get("Strength") * (0.5F + 0.5F * pulse));
        }
        m = Modules.get("Damage Flash");
        if (m.on && p.hurtTime > 0) edges(g, m.color(), m.get("Strength") * p.hurtTime / 10F);
        m = Modules.get("Speed Lines");
        if (m.on && p.isSprinting() && mc.screen == null) {
            java.util.Random r = new java.util.Random(System.currentTimeMillis() / 60);
            for (int i = 0; i < m.pick("Amount"); i++) {
                int len = 10 + r.nextInt(w / 8 + 1);
                int y = r.nextInt(h);
                int x = r.nextBoolean() ? r.nextInt(w / 10 + 1) : w - len - r.nextInt(w / 10 + 1);
                g.fill(x, y, x + len, y + 1, ARGB.color(90, m.color()));
            }
        }
        m = Modules.get("Cinema Bars");
        if (m.on) {
            int bar = Math.round(h * m.get("Height"));
            g.fill(0, 0, w, bar, 0xFF000000);
            g.fill(0, h - bar, w, h, 0xFF000000);
        }
    }

    private static void hitMarker(GuiGraphics g) {
        Module m = Modules.get("Hit Marker");
        if (!m.on || System.currentTimeMillis() - VisualClient.lastHit > m.get("Time")) return;
        int x = g.guiWidth() / 2;
        int y = g.guiHeight() / 2;
        int c = m.color();
        for (int i = 3; i < 3 + m.pick("Size"); i++) {
            g.fill(x - i, y - i, x - i + 1, y - i + 1, c);
            g.fill(x + i, y - i, x + i + 1, y - i + 1, c);
            g.fill(x - i, y + i, x - i + 1, y + i + 1, c);
            g.fill(x + i, y + i, x + i + 1, y + i + 1, c);
        }
    }

    static void crosshair(GuiGraphics g) {
        Module m = Modules.get("Crosshair");
        int x = g.guiWidth() / 2;
        int y = g.guiHeight() / 2;
        int c = m.color();
        int style = m.pick("Style");
        int len = m.pick("Size");
        int gap = m.pick("Gap");
        int t = m.pick("Thickness");
        int o = t / 2;
        if (style == 0 || style == 3) {
            g.fill(x - gap - len, y - o, x - gap, y - o + t, c);
            g.fill(x + gap + 1, y - o, x + gap + 1 + len, y - o + t, c);
            g.fill(x - o, y + gap + 1, x - o + t, y + gap + 1 + len, c);
            if (style == 0) g.fill(x - o, y - gap - len, x - o + t, y - gap, c);
        } else if (style == 2) {
            int r = len + gap;
            for (int i = 0; i < 48; i++) {
                int px = x + Math.round(Mth.cos(i * Mth.TWO_PI / 48) * r);
                int py = y + Math.round(Mth.sin(i * Mth.TWO_PI / 48) * r);
                g.fill(px - o, py - o, px - o + t, py - o + t, c);
            }
        } else if (style == 4) {
            for (int i = gap; i < gap + len; i++) {
                for (int sx = -1; sx <= 1; sx += 2) {
                    for (int sy = -1; sy <= 1; sy += 2) g.fill(x + sx * i, y + sy * i, x + sx * i + t, y + sy * i + t, c);
                }
            }
        }
        if (m.flag("Dot") || style == 1) g.fill(x - o, y - o, x - o + t, y - o + t, c);
    }

    private static void notes(GuiGraphics g) {
        long now = System.currentTimeMillis();
        float life = Modules.get("Notifications").get("Seconds") * 1000;
        NOTES.removeIf(n -> now - Long.parseLong(n[1]) > life);
        int y = g.guiHeight() - 50;
        for (String[] n : NOTES) {
            float age = now - Long.parseLong(n[1]);
            float slide = Mth.clamp(Math.min(age, life - age) / 200F, 0, 1);
            int w = Gfx.width(n[0]) + 16;
            int x = g.guiWidth() - Math.round((w + 6) * slide);
            Gfx.round(g, x, y, w, 17, 5, PANEL);
            g.fill(x + 5, y + 15, x + 5 + (int) ((w - 10) * (1 - age / life)), y + 16, Theme.accent(0));
            Gfx.text(g, n[0], x + 8, y + 4, 0xFFF0EEFF);
            y -= 20;
        }
    }
}
