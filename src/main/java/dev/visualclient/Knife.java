package dev.visualclient;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.visualclient.mixin.ItemInHandRendererAccessor;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Matrix3f;
import org.joml.Quaternionf;


/** Draws your arm holding a custom knife in place of a sword. */
public final class Knife {
    static final String[] SKINS = {"galaxy", "fade", "crimson", "emerald", "gold", "steel",
            "lava", "frost", "sakura", "circuit", "dragon", "void",
            "gecko", "tiger", "snake", "camo", "ocean", "rainbow"};
    private static final long DURATION_MS = 2400;
    private static final Matrix3f VIEW = new Matrix3f();
    private static long inspectStart;

    // Butterfly flipping with the safe handle in your hand. The blade swings on that handle's pin and the
    // bite handle swings on the blade: close, flick open, roll over, and catch. Angles are as you see them.
    private static final float[] TIMES = {0.00F, 0.11F, 0.23F, 0.32F, 0.44F, 0.57F, 0.70F, 0.83F, 1.00F};
    private static final float[] BLADE = {0, 0, 180, 180, 0, -180, -360, -360, -360};
    private static final float[] BITE = {0, -180, 0, 0, 0, -360, -360, -540, -720};
    private static final float[] TURN = {0, 14, -22, 0, 18, -30, 28, -12, 0};

    // Karambit: flick out, twirl on the ring into a forward grip, show both faces, twirl back
    private static final float[] K_TIMES = {0.00F, 0.07F, 0.36F, 0.50F, 0.64F, 0.92F, 1.00F};
    private static final float[] K_SPIN = {0, 35, -900, -900, -900, -1800, -1800};
    private static final float[] K_SHOW = {0, 0, 0, 45, -40, 0, 0};

    public static void inspect() {
        if (System.currentTimeMillis() - inspectStart > duration()) {
            inspectStart = System.currentTimeMillis();
        }
    }

    private static long duration() {
        return (long) (DURATION_MS / Modules.get("Custom Knife").get("Inspect speed"));
    }

    public static void stop() {
        inspectStart = 0;
    }

    private static float smooth(float t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static float track(float[] values, float p) {
        return track(TIMES, values, p);
    }

    private static float track(float[] times, float[] values, float p) {
        for (int i = 1; i < times.length; i++) {
            if (p <= times[i]) {
                return Mth.lerp(smooth((p - times[i - 1]) / (times[i] - times[i - 1])), values[i - 1], values[i]);
            }
        }
        return values[values.length - 1];
    }

    public static void render(ItemInHandRenderer renderer, AbstractClientPlayer player, HumanoidArm arm,
                              float swing, float equip, PoseStack pose, SubmitNodeCollector collector, int light) {
        Module custom = Modules.get("Custom Knife");
        int type = custom.pick("Model") + 1;
        float p = (System.currentTimeMillis() - inspectStart) / (float) duration();
        if (p < 0 || p > 1) p = 0;
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        pose.last().normal().invert(VIEW); // remember the camera's frame before posing the knife
        Matrix3f view = new Matrix3f(VIEW);

        // Raise the knife toward the middle while inspecting
        float raise = smooth(p / 0.14F) * smooth((1 - p) / 0.14F);
        // The same swing path vanilla uses for the arm, so the knife stays in the fist
        float root = Mth.sqrt(swing);
        float sx = side * -0.3F * Mth.sin(root * Mth.PI);
        float sy = 0.4F * Mth.sin(root * Mth.TWO_PI);
        float sz = -0.4F * Mth.sin(swing * Mth.PI);
        float rx = side * -0.17F * raise;
        float ry = 0.09F * raise;

        if (custom.flag("Stay bright") && !"gecko".equals(SKINS[Math.floorMod(custom.pick("Finish"), SKINS.length)])) light = 0xF000F0; // full brightness, even at night

        // The arm and knife move together: swinging, equipping and inspecting
        float down = -equip * 0.6F;
        if (!player.isInvisible() && custom.flag("Show arm")) {
            pose.pushPose();
            pose.translate(rx + sx + side * custom.get("Move X"), ry + sy + down + custom.get("Move Y"), sz);
            // Places vanilla's arm so the fist sits behind the handle (mirrored for left hand)
            pose.translate(side * 0.5245F, -1.1978F, -1.6987F);
            pose.mulPose(new Quaternionf(0.1419F, side * -0.6746F, side * 0.6465F, 0.3268F).normalize());
            ((ItemInHandRendererAccessor) renderer).visualclient$renderPlayerArm(pose, collector, light, 0, 0, arm);
            pose.popPose();
        }

        pose.pushPose();
        pose.translate(side * 0.40F + rx + sx, -0.165F + ry + sy - equip * 0.6F, -0.73F + sz);
        pose.translate(side * custom.get("Move X"), custom.get("Move Y"), 0);
        pose.mulPose(Axis.ZP.rotationDegrees(side * custom.get("Tilt")));
        float size = custom.get("Size");
        pose.scale(size, size, size);

        if (type == 1) {
            turn(pose, side * -20, side * (28 + track(TURN, p)), 0.48F);
            pose.translate(0, (8 - 3.5F) / 16F, 0); // held near the bottom of the handles
            float pinSafe = -0.7F / 16F;
            float pinBite = 0.7F / 16F;
            // Starts closed as you pull it out and swings open
            float blade = track(BLADE, p) + 180 * Mth.clamp(equip * 1.6F, 0, 1);
            float bite = track(BITE, p);
            draw(view, "bali_handle_a", pinSafe * side, 0, pose, collector, light);
            pose.translate(pinSafe * side, 0, 0); // everything else hangs off the safe handle's pin
            pose.mulPose(Axis.ZP.rotationDegrees(side * blade));
            pose.translate(-pinSafe * side, 0, 0);
            draw(view, "bali_blade", 0, 0, pose, collector, light);
            draw(view, "bali_handle_b", pinBite * side, side * (bite - track(BLADE, p)
                    - 180 * Mth.clamp(equip * 1.6F, 0, 1)), pose, collector, light);
        } else if (type == 2) {
            // Reverse grip, measured from the reference: ring up at the thumb, blade sweeping inward
            pose.translate(side * -0.0032F, 0.1874F, 0.01F);
            turn(pose, side * (-5 + track(K_TIMES, K_SHOW, p)), 0, 0.61F);
            pose.mulPose(Axis.ZP.rotationDegrees(side * track(K_TIMES, K_SPIN, p))); // spins on the ring
            if (side < 0) pose.mulPose(Axis.YP.rotationDegrees(180)); // curve the other way for left hand
            pose.translate(0, (8 - 1.7F) / 16F, 0);
            draw(view, "karambit", 0, 0, pose, collector, light);
        } else {
            turn(pose, side * -20, side * 20, 0.55F);
            pose.translate(0, (8 - 4.5F) / 16F + 0.7F * Mth.sin(smooth((p - 0.2F) / 0.6F) * Mth.PI), 0);
            pose.mulPose(Axis.XP.rotationDegrees(-720 * smooth((p - 0.2F) / 0.6F)));
            draw(view, "dagger", 0, 0, pose, collector, light);
        }
        pose.popPose();
    }

    private static void turn(PoseStack pose, float yaw, float roll, float scale) {
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.mulPose(Axis.ZP.rotationDegrees(roll));
        pose.scale(scale, scale, scale);
    }

    private static void draw(Matrix3f view, String part, float pin, float angle, PoseStack pose,
                             SubmitNodeCollector collector, int light) {
        pose.pushPose();
        pose.translate(pin, 0, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(angle));
        String skin = SKINS[Math.floorMod(Modules.get("Custom Knife").pick("Finish"), SKINS.length)];
        KnifeMesh.submit(part, skin, view, pose, collector, light);
        pose.popPose();
    }
}
