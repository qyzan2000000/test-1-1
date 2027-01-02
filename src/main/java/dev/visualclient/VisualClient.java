package dev.visualclient;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.HitResult;
import org.lwjgl.glfw.GLFW;

import java.util.HashSet;
import java.util.Set;

public class VisualClient implements ClientModInitializer {
    static final long STARTED = System.currentTimeMillis();
    static long lastHit;
    static int combo;
    private static KeyMapping zoomKey;
    private static final Set<Integer> held = new HashSet<>();
    private static boolean useWasDown, wasRaining;
    private static long lastInspect = System.currentTimeMillis();
    private static float zoom = 1;
    private static long zoomFrame;
    private static float cycle;

    public static boolean knifeEnabled() {
        return Modules.on("Custom Knife");
    }

    /** Applies Custom FOV while keeping vanilla's sprint and potion effects. */
    public static float fov(float vanilla) {
        Module m = Modules.get("Custom FOV");
        if (m == null || !m.on) return vanilla;
        int setting = Minecraft.getInstance().options.fov().get();
        return Math.min(175, vanilla * m.get("FOV") / setting);
    }

    /** How much to divide the field of view by. */
    public static float zoomFactor() {
        Module m = Modules.get("Zoom");
        if (m == null) return 1;
        float goal = m.on && zoomKey != null && zoomKey.isDown() ? m.get("Amount") : 1;
        long now = System.nanoTime();
        float step = Mth.clamp((now - zoomFrame) / 80_000_000F, 0, 1);
        zoomFrame = now;
        zoom = m.flag("Smooth") ? Mth.lerp(step, zoom, goal) : goal;
        return zoom;
    }

    @Override
    public void onInitializeClient() {
        Hud.init();
        Modules.load();

        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("visualclient", "main"));
        KeyMapping menuKey = bind("menu", GLFW.GLFW_KEY_RIGHT_SHIFT, category);
        zoomKey = bind("zoom", GLFW.GLFW_KEY_C, category);
        KeyMapping inspectKey = bind("inspect", GLFW.GLFW_KEY_V, category);

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("visualclient", "hud"), Hud::render);
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, original -> (graphics, delta) -> {
            if (Modules.on("Crosshair") && Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
                Hud.crosshair(graphics);
            } else {
                original.render(graphics, delta);
            }
        });

        WorldRenderEvents.AFTER_ENTITIES.register(JumpRings::render);
        WorldRenderEvents.AFTER_ENTITIES.register(Slash::render);

        // every click on attack, whether or not it lands
        ClientPreAttackCallback.EVENT.register((client, player, clicks) -> {
            if (clicks > 0 && client.screen == null && knifeEnabled() && !player.isSpectator()
                    && player.getMainHandItem().is(ItemTags.SWORDS)) {
                Slash.swing();
            }
            return false;
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.consumeClick()) {
                if (client.screen == null) client.setScreen(new ClickGui());
            }
            if (client.player == null || client.level == null) {
                combo = 0;
                JumpRings.clear();
                Slash.clear();
                return;
            }
            keybinds(client);
            knife(client, inspectKey);
            fullbright(client.player);
            Camouflage.tick(client);
            world(client.level);
            Effects.tick(client);
            if (client.player.hurtTime > 0 || System.currentTimeMillis() - lastHit > 3000) combo = 0;
        });

        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (level.isClientSide() && level instanceof ClientLevel client && !player.isSpectator()) {
                lastHit = System.currentTimeMillis();
                combo++;
                Effects.hit(client, entity);
                Slash.landed();
            }
            return InteractionResult.PASS;
        });
    }

    private static KeyMapping bind(String name, int key, KeyMapping.Category category) {
        return KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.visualclient." + name, InputConstants.Type.KEYSYM, key, category));
    }

    /** Per-feature keys set from the menu. */
    private static void keybinds(Minecraft client) {
        for (Module m : Modules.all()) {
            if (m.key < 0) continue;
            boolean down = client.screen == null && InputConstants.isKeyDown(client.getWindow(), m.key);
            if (down && held.add(m.key)) {
                for (Module other : Modules.all()) {
                    if (other.key != m.key) continue;
                    other.on = !other.on;
                    Hud.notify(other);
                }
                Modules.save();
            } else if (!down) {
                held.remove(m.key);
            }
        }
    }

    private static void knife(Minecraft client, KeyMapping inspectKey) {
        LocalPlayer p = client.player;
        boolean use = client.options.keyUse.isDown();
        boolean onBlock = client.hitResult != null && client.hitResult.getType() == HitResult.Type.BLOCK;
        boolean sword = p.getMainHandItem().is(ItemTags.SWORDS);
        boolean pressed = false;
        while (inspectKey.consumeClick()) pressed = true;
        boolean clicked = Modules.on("Click Inspect") && use && !useWasDown && !onBlock;
        Module auto = Modules.get("Auto Inspect");
        boolean idle = auto.on && System.currentTimeMillis() - lastInspect > auto.get("Every seconds") * 1000
                && System.currentTimeMillis() - lastHit > 3000;
        if (sword && client.screen == null && (pressed || clicked || idle)) {
            Knife.inspect();
            lastInspect = System.currentTimeMillis();
        }
        if (!sword || client.options.keyAttack.isDown()) Knife.stop();
        useWasDown = use;
    }

    private static void world(ClientLevel level) {
        Module time = Modules.get("Time Changer");
        if (time.on) {
            if (time.flag("Cycle")) cycle = (cycle + time.get("Speed")) % 24000;
            else cycle = 0;
            level.getLevelData().setDayTime((long) (time.get("Time") + cycle) % 24000);
        }
        Module rain = Modules.get("Fake Rain");
        if (rain.on) {
            level.setRainLevel(rain.get("Amount"));
            level.setThunderLevel(rain.flag("Thunder") ? 1 : 0);
        } else if (Modules.on("Clear Weather") || wasRaining) {
            level.setRainLevel(0);
            level.setThunderLevel(0);
        }
        wasRaining = rain.on;
    }

    /** A hidden night vision effect that only exists on your client. */
    private static void fullbright(LocalPlayer player) {
        boolean on = Modules.on("Fullbright");
        MobEffectInstance current = player.getEffect(MobEffects.NIGHT_VISION);
        boolean ours = current != null && current.isInfiniteDuration() && !current.showIcon();
        if (on && current == null) {
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,
                    MobEffectInstance.INFINITE_DURATION, 0, false, false, false));
        } else if (!on && ours) {
            player.removeEffect(MobEffects.NIGHT_VISION);
        }
    }
}
