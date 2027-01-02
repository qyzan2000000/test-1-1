package dev.visualclient;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.Random;

/** A glowing cut through the air each time you swing a custom knife, with sparks when it lands. */
final class Slash {
    private static final int STEPS = 48;
    // edge and glow colour for each knife finish, in the order of Knife.SKINS
    private static final int[][] FINISH = {
            {0xB98CFF, 0x5A2FE0}, {0xFFD36B, 0xD93C9C}, {0xFF7A7A, 0xB0101E}, {0x8CFFC4, 0x0F9E5C},
            {0xFFF0A8, 0xD99A10}, {0xFFFFFF, 0x8FA6C8}, {0xFFD060, 0xE8420A}, {0xF0FFFF, 0x3FB8FF},
            {0xFFE0EC, 0xFF6FA8}, {0x9CFFD0, 0x00B86B}, {0xFFB060, 0x9C1F12}, {0xC8A8FF, 0x2A0A66},
            {0xD8FF9C, 0x4F9E2A}, {0xFFC070, 0xE06A00}, {0xD8E890, 0x6E7A20}, {0xC8D89C, 0x55703A},
            {0x9CF0FF, 0x0A6FC0}, {0xFFFFFF, 0xFF4FD8}};
    private static final Random RANDOM = new Random();

    private static final class Cut {
        final long start = System.currentTimeMillis();
        final float tilt;
        final int direction;
        final long seed = RANDOM.nextLong();
        boolean hit;

        Cut(float tilt, int direction) {
            this.tilt = tilt;
            this.direction = direction;
        }
    }

    private static final ArrayDeque<Cut> CUTS = new ArrayDeque<>();
    private static int combo;

    static void swing() {
        Module m = Modules.get("Knife Slash");
        if (!m.on) return;
        // alternate forehand and backhand, never quite the same angle twice
        int direction = (combo++ & 1) == 0 ? 1 : -1;
        CUTS.add(new Cut(direction * (0.45F + RANDOM.nextFloat() * 0.35F), direction));
        while (CUTS.size() > 4) CUTS.poll();
        if (m.flag("Sound")) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(
                    SoundEvents.PLAYER_ATTACK_SWEEP, 1.5F + RANDOM.nextFloat() * 0.25F, 0.3F));
        }
    }

    static void landed() {
        Cut last = CUTS.peekLast();
        if (last != null && System.currentTimeMillis() - last.start < 100) last.hit = true;
    }

    static void clear() {
        CUTS.clear();
    }

    static void render(WorldRenderContext context) {
        Module m = Modules.get("Knife Slash");
        if (!m.on || CUTS.isEmpty() || !Minecraft.getInstance().options.getCameraType().isFirstPerson()) return;
        long now = System.currentTimeMillis();
        float life = m.get("Seconds") * 1000;
        CUTS.removeIf(c -> now - c.start > life);

        Quaternionf camera = context.worldState().cameraRenderState.orientation;
        PoseStack pose = context.matrices();
        VertexConsumer buffer = context.consumers().getBuffer(RenderTypes.lightning()); // additive glow
        int finish = Math.floorMod(Modules.get("Custom Knife").pick("Finish"), FINISH.length);
        int edge = 0xFF000000 | FINISH[finish][0];
        int glow = 0xFF000000 | FINISH[finish][1];
        float size = m.get("Size");

        for (Cut c : CUTS) {
            float age = (now - c.start) / life;
            float head = 1 - (float) Math.pow(1 - Math.min(1, age / 0.45F), 3); // the tip races across
            float tail = Mth.clamp((age - 0.15F) / 0.85F, 0, 1);                // the trail catches up
            float fade = 1 - age * age;
            arc(buffer, pose, camera, c.tilt, c.direction, size, head, tail, fade, edge, glow);
            if (c.hit) {
                arc(buffer, pose, camera, -c.tilt, -c.direction, size * 0.8F, head, tail, fade, edge, glow);
                sparks(buffer, pose, camera, c.seed, size, age, edge, glow);
            }
        }
    }

    private static void arc(VertexConsumer buffer, PoseStack pose, Quaternionf camera, float tilt, int direction,
                            float size, float head, float tail, float fade, int edge, int glow) {
        if (head - tail < 0.01F) return;
        float cos = Mth.cos(tilt);
        float sin = Mth.sin(tilt);
        for (int i = 0; i < STEPS; i++) {
            float[][] a = point(tail + (head - tail) * i / STEPS, tail, head, direction, size);
            float[][] b = point(tail + (head - tail) * (i + 1) / STEPS, tail, head, direction, size);
            float ha = fade * i / STEPS;
            float hb = fade * (i + 1) / STEPS;
            // wide coloured glow on the inside, thin bright edge on the outside
            quad(buffer, pose, camera, cos, sin, a[0], a[1], b[1], b[0],
                    Theme.alpha(glow, 0), Theme.alpha(glow, ha * 0.8F), Theme.alpha(glow, hb * 0.8F), Theme.alpha(glow, 0));
            quad(buffer, pose, camera, cos, sin, a[1], a[2], b[2], b[1],
                    Theme.alpha(edge, ha), Theme.alpha(edge, 0), Theme.alpha(edge, 0), Theme.alpha(edge, hb));
        }
    }

    /** Inner, cutting edge and outer points of the crescent at position t (0 to 1) along the swing. */
    private static float[][] point(float t, float tail, float head, int direction, float size) {
        float angle = Mth.HALF_PI + direction * (1.15F - 2.3F * t);
        float taper = Mth.sin(Mth.PI * Mth.clamp((t - tail) / Math.max(0.001F, head - tail), 0, 1) * 0.92F + 0.04F);
        float radius = 0.55F * size;
        float[] radii = {radius - 0.17F * size * taper, radius, radius + 0.022F * size * taper};
        float[][] points = new float[3][];
        for (int k = 0; k < 3; k++) {
            points[k] = new float[]{Mth.cos(angle) * radii[k], Mth.sin(angle) * radii[k] - radius * 0.8F};
        }
        return points;
    }

    private static void sparks(VertexConsumer buffer, PoseStack pose, Quaternionf camera, long seed, float size,
                               float age, int edge, int glow) {
        Random random = new Random(seed);
        float out = 1 - (1 - age) * (1 - age);
        for (int i = 0; i < 18; i++) {
            float angle = random.nextFloat() * Mth.TWO_PI;
            float reach = (0.2F + random.nextFloat() * 0.45F) * size;
            float far = 0.04F + reach * out;
            float near = far - reach * 0.35F * (1 - age);
            float w = 0.006F * size * (1 - age);
            float x = Mth.cos(angle);
            float y = Mth.sin(angle);
            int color = i % 2 == 0 ? edge : glow;
            quad(buffer, pose, camera, 1, 0,
                    new float[]{x * near, y * near}, new float[]{x * far - y * w, y * far + x * w},
                    new float[]{x * (far + w * 2), y * (far + w * 2)}, new float[]{x * far + y * w, y * far - x * w},
                    Theme.alpha(color, 0), Theme.alpha(color, 1 - age), Theme.alpha(color, 1 - age),
                    Theme.alpha(color, 1 - age));
        }
    }

    /** Places a flat shape just in front of your eyes. Drawn with both windings so it always shows. */
    private static void quad(VertexConsumer buffer, PoseStack pose, Quaternionf camera, float cos, float sin,
                             float[] a, float[] b, float[] c, float[] d, int ca, int cb, int cc, int cd) {
        float[][] corners = {a, b, c, d};
        int[] colors = {ca, cb, cc, cd};
        Vector3f[] world = new Vector3f[4];
        for (int i = 0; i < 4; i++) {
            float x = corners[i][0] * cos - corners[i][1] * sin;
            float y = corners[i][0] * sin + corners[i][1] * cos;
            world[i] = camera.transform(new Vector3f(x, y, -0.9F));
        }
        for (int i = 0; i < 4; i++) buffer.addVertex(pose.last(), world[i].x, world[i].y, world[i].z).setColor(colors[i]);
        for (int i = 3; i >= 0; i--) buffer.addVertex(pose.last(), world[i].x, world[i].y, world[i].z).setColor(colors[i]);
    }
}
