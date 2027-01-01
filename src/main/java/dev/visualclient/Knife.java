package dev.visualclient;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.visualclient.mixin.ItemInHandRendererAccessor;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.Map;

/** Draws your arm holding a custom knife in place of a sword. */
public final class Knife {
    public static final String[] NAMES = {"Off", "Butterfly", "Karambit", "Dagger"};
    public static final String[] SKINS = {"galaxy", "fade", "crimson", "emerald", "gold", "steel"};
    private static final long DURATION_MS = 2400;
    private static final Map<String, ItemStack> PARTS = new HashMap<>();
    private static long inspectStart;

    // Butterfly flip, as keyframes over the inspect (0 to 1). Angles are in degrees.
    private static final float[] TIMES = {0.00F, 0.12F, 0.26F, 0.40F, 0.54F, 0.68F, 0.84F, 1.00F};
    private static final float[] BITE = {0, 0, 180, 360, 180, 360, 720, 720};
    private static final float[] SAFE = {0, 0, 0, -180, -360, -360, -360, -360};
    private static final float[] TURN = {0, -25, 35, -40, 50, -20, 0, 0};

    public static void inspect() {
        if (System.currentTimeMillis() - inspectStart > DURATION_MS) {
            inspectStart = System.currentTimeMillis();
        }
    }

    public static void stop() {
        inspectStart = 0;
    }

    public static String skinName() {
        String s = SKINS[Math.floorMod(VisualClient.config.skin, SKINS.length)];
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static ItemStack part(String name) {
        String full = name + "_" + SKINS[Math.floorMod(VisualClient.config.skin, SKINS.length)];
        return PARTS.computeIfAbsent(full, n -> {
            ItemStack stack = new ItemStack(Items.STICK);
            stack.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath("visualclient", n));
            return stack;
        });
    }

    private static float smooth(float t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static float track(float[] values, float p) {
        for (int i = 1; i < TIMES.length; i++) {
            if (p <= TIMES[i]) {
                return Mth.lerp(smooth((p - TIMES[i - 1]) / (TIMES[i] - TIMES[i - 1])), values[i - 1], values[i]);
            }
        }
        return values[values.length - 1];
    }

    public static void render(ItemInHandRenderer renderer, AbstractClientPlayer player, HumanoidArm arm,
                              float swing, float equip, PoseStack pose, SubmitNodeCollector collector, int light) {
        int type = Math.floorMod(VisualClient.config.knife, NAMES.length);
        float p = (System.currentTimeMillis() - inspectStart) / (float) DURATION_MS;
        if (p < 0 || p > 1) p = 0;
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;

        // Raise the knife toward the middle while inspecting
        float raise = smooth(p / 0.14F) * smooth((1 - p) / 0.14F);
        // The same swing path vanilla uses for the arm, so the knife stays in the fist
        float root = Mth.sqrt(swing);
        float sx = side * -0.3F * Mth.sin(root * Mth.PI);
        float sy = 0.4F * Mth.sin(root * Mth.TWO_PI);
        float sz = -0.4F * Mth.sin(swing * Mth.PI);
        float rx = side * -0.17F * raise;
        float ry = 0.09F * raise;

        if (!player.isInvisible()) {
            pose.pushPose();
            pose.translate(side * -0.02F + rx, 0.12F + ry, -0.12F);
            ((ItemInHandRendererAccessor) renderer).visualclient$renderPlayerArm(
                    pose, collector, light, equip, swing, arm);
            pose.popPose();
        }

        pose.pushPose();
        pose.translate(side * 0.40F + rx + sx, -0.165F + ry + sy - equip * 0.6F, -0.73F + sz);

        if (type == 1) {
            turn(pose, side * -20, side * (28 + track(TURN, p)), 0.48F);
            pose.translate(0, (8 - 3.5F) / 16F, 0); // held near the bottom of the handles
            float draw = 180 * Mth.clamp(equip * 2, 0, 1); // flips open as you pull it out
            draw(renderer, player, "bali_blade", 0, 0, pose, collector, light);
            draw(renderer, player, "bali_handle_a", -0.7F / 16F, side * track(SAFE, p), pose, collector, light);
            draw(renderer, player, "bali_handle_b", 0.7F / 16F, side * (track(BITE, p) + draw), pose, collector, light);
        } else if (type == 2) {
            // Reverse grip: ring up, blade curving down and forward
            turn(pose, side * (-20 + 55 * Mth.sin(smooth((p - 0.7F) / 0.25F) * Mth.PI)), side * 165, 0.62F);
            pose.translate((8 - 8.2F) / 16F, (8 - 6F) / 16F, 0);
            float ring = (1.7F - 8F) / 16F;
            pose.translate(0, ring, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(side * -1080 * smooth((p - 0.1F) / 0.6F)));
            pose.translate(0, -ring, 0);
            draw(renderer, player, "karambit", 0, 0, pose, collector, light);
        } else {
            turn(pose, side * -20, side * 20, 0.55F);
            pose.translate(0, (8 - 4.5F) / 16F + 0.7F * Mth.sin(smooth((p - 0.2F) / 0.6F) * Mth.PI), 0);
            pose.mulPose(Axis.XP.rotationDegrees(-720 * smooth((p - 0.2F) / 0.6F)));
            draw(renderer, player, "dagger", 0, 0, pose, collector, light);
        }
        pose.popPose();
    }

    private static void turn(PoseStack pose, float yaw, float roll, float scale) {
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.mulPose(Axis.ZP.rotationDegrees(roll));
        pose.scale(scale, scale, scale);
    }

    private static void draw(ItemInHandRenderer renderer, AbstractClientPlayer player, String name, float pin,
                             float angle, PoseStack pose, SubmitNodeCollector collector, int light) {
        pose.pushPose();
        pose.translate(pin, 0, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(angle));
        renderer.renderItem(player, part(name), ItemDisplayContext.NONE, pose, collector, light);
        pose.popPose();
    }
}
