package dev.visualclient;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Supplier;

public class MenuScreen extends Screen {
    private int row;

    public MenuScreen() {
        super(Component.literal("Visual Client"));
    }

    @Override
    protected void init() {
        Config c = VisualClient.config;
        row = 0;
        add(() -> "Info HUD: " + onOff(c.info), () -> c.info = !c.info);
        add(() -> "Keystrokes: " + onOff(c.keystrokes), () -> c.keystrokes = !c.keystrokes);
        add(() -> "Armor: " + onOff(c.armor), () -> c.armor = !c.armor);
        add(() -> "Crosshair: " + onOff(c.crosshair), () -> c.crosshair = !c.crosshair);
        add(() -> "Fullbright: " + onOff(c.fullbright), () -> c.fullbright = !c.fullbright);
        add(() -> "Clear weather: " + onOff(c.clearWeather), () -> c.clearWeather = !c.clearWeather);
        add(() -> "Hit particles: " + onOff(c.hitParticles), () -> c.hitParticles = !c.hitParticles);
        add(() -> "Theme: " + Hud.COLOR_NAMES[Math.floorMod(c.color, Hud.COLORS.length)],
                () -> c.color = (c.color + 1) % Hud.COLORS.length);
        add(() -> "Sky: " + Sky.SKIES[Math.floorMod(c.sky, Sky.SKIES.length)],
                () -> c.sky = (c.sky + 1) % Sky.SKIES.length);
        add(() -> "Fog: " + Sky.FOGS[Math.floorMod(c.fog, Sky.FOGS.length)],
                () -> c.fog = (c.fog + 1) % Sky.FOGS.length);
        add(() -> "Knife: " + Knife.NAMES[Math.floorMod(c.knife, Knife.NAMES.length)],
                () -> c.knife = (c.knife + 1) % Knife.NAMES.length);
        add(() -> "Skin: " + Knife.skinName(),
                () -> c.skin = (c.skin + 1) % Knife.SKINS.length);
        add(() -> "Module list: " + onOff(c.moduleList), () -> c.moduleList = !c.moduleList);
        add(() -> "Target HUD: " + onOff(c.targetHud), () -> c.targetHud = !c.targetHud);
        add(() -> "Potion HUD: " + onOff(c.potions), () -> c.potions = !c.potions);
        add(() -> "Low health: " + onOff(c.lowHealth), () -> c.lowHealth = !c.lowHealth);
        add(() -> "Jump circles: " + onOff(c.jumpCircles), () -> c.jumpCircles = !c.jumpCircles);
        add(() -> "Trail: " + onOff(c.trail), () -> c.trail = !c.trail);
        String[] times = {"Server", "Day", "Sunset", "Night"};
        add(() -> "Sky time: " + times[Math.floorMod(c.time, times.length)],
                () -> c.time = (c.time + 1) % times.length);
    }

    private void add(Supplier<String> label, Runnable action) {
        int x = width / 2 - 158 + (row % 3) * 106;
        int y = height / 8 + 16 + (row / 3) * 22;
        row++;
        addRenderableWidget(Button.builder(Component.literal(label.get()), button -> {
            action.run();
            button.setMessage(Component.literal(label.get()));
        }).bounds(x, y, 104, 20).build());
    }

    private static String onOff(boolean value) {
        return value ? "ON" : "OFF";
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        g.drawCenteredString(font, title, width / 2, height / 8, 0xFFFFFFFF);
    }

    @Override
    public void onClose() {
        VisualClient.config.save();
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
