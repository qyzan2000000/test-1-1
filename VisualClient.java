package dev.visualclient;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import org.lwjgl.glfw.GLFW;

public class VisualClient implements ClientModInitializer {
    public static Config config;
    private static KeyMapping zoomKey;
    private static boolean useWasDown;
    static long lastHit;
    static final long STARTED = System.currentTimeMillis();
    private static boolean wasOnGround = true;

    public static boolean zooming() {
        return zoomKey != null && zoomKey.isDown();
    }

    @Override
    public void onInitializeClient() {
        config = Config.load();

        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("visualclient", "main"));
        KeyMapping menuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.visualclient.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));
        zoomKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.visualclient.zoom", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C, category));

        KeyMapping inspectKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.visualclient.inspect", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, category));

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("visualclient", "hud"), Hud::render);
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, original -> (graphics, delta) -> {
            if (config.crosshair && Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
                Hud.crosshair(graphics);
            } else {
                original.render(graphics, delta);
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.consumeClick()) {
                if (client.screen == null) client.setScreen(new MenuScreen());
            }
            if (client.player == null || client.level == null) return;

            fullbright(client.player);
            particles(client);

            // Inspect on right-click (not while using a block) or with the inspect key
            boolean use = client.options.keyUse.isDown();
            boolean onBlock = client.hitResult != null && client.hitResult.getType() == HitResult.Type.BLOCK;
            boolean holdingSword = client.player.getMainHandItem().is(ItemTags.SWORDS);
            boolean pressed = false;
            while (inspectKey.consumeClick()) pressed = true;
            if (holdingSword && client.screen == null && (pressed || (use && !useWasDown && !onBlock))) {
                Knife.inspect();
            }
            if (!holdingSword || client.options.keyAttack.isDown()) Knife.stop();
            useWasDown = use;
            if (config.clearWeather) {
                client.level.setRainLevel(0);
                client.level.setThunderLevel(0);
            }
            if (config.time > 0) {
                long[] times = {6000L, 12500L, 18000L}; // day, sunset, night
                client.level.getLevelData().setDayTime(times[(config.time - 1) % times.length]);
            }
        });

        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (level.isClientSide()) lastHit = System.currentTimeMillis();
            if (config.hitParticles && level.isClientSide() && player instanceof LocalPlayer local) {
                local.crit(entity);
                local.magicCrit(entity);
            }
            return InteractionResult.PASS;
        });
    }

    /** Jump circles and a movement trail, drawn only on your client. */
    private static void particles(Minecraft client) {
        LocalPlayer p = client.player;
        if (client.isPaused()) return;
        boolean jumped = wasOnGround && !p.onGround() && p.getDeltaMovement().y > 0;
        if (config.jumpCircles && jumped) {
            for (int i = 0; i < 24; i++) {
                double a = Math.PI * 2 * i / 24;
                client.level.addParticle(ParticleTypes.END_ROD,
                        p.getX() + Math.cos(a) * 0.6, p.getY() + 0.05, p.getZ() + Math.sin(a) * 0.6,
                        Math.cos(a) * 0.04, 0, Math.sin(a) * 0.04);
            }
        }
        wasOnGround = p.onGround();

        double dx = p.getDeltaMovement().x;
        double dz = p.getDeltaMovement().z;
        if (config.trail && dx * dx + dz * dz > 0.005) {
            client.level.addParticle(ParticleTypes.END_ROD, p.getX(), p.getY() + 0.1, p.getZ(), 0, 0, 0);
        }
    }

    /** A hidden night vision effect that only exists on your client. */
    private static void fullbright(LocalPlayer player) {
        MobEffectInstance current = player.getEffect(MobEffects.NIGHT_VISION);
        boolean ours = current != null && current.isInfiniteDuration() && !current.showIcon();
        if (config.fullbright && current == null) {
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,
                    MobEffectInstance.INFINITE_DURATION, 0, false, false, false));
        } else if (!config.fullbright && ours) {
            player.removeEffect(MobEffects.NIGHT_VISION);
        }
    }
}
