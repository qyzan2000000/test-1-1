package dev.visualclient;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;

/** Smooth glowing rings that spread out from where you jumped. */
final class JumpRings {
    private static final int SEGMENTS = 128;
    private record Ring(double x, double y, double z, long start) {
    }

    private static final ArrayDeque<Ring> RINGS = new ArrayDeque<>();

    static void add(double x, double y, double z) {
        RINGS.add(new Ring(x, y + 0.04, z, System.currentTimeMillis()));
        while (RINGS.size() > 8) RINGS.poll();
    }

    static void clear() {
        RINGS.clear();
    }

    static void render(WorldRenderContext context) {
        Module m = Modules.get("Jump Circles");
        if (!m.on || RINGS.isEmpty()) return;
        long now = System.currentTimeMillis();
        float life = m.get("Seconds") * 1000;
        RINGS.removeIf(r -> now - r.start > life);

        Vec3 camera = context.worldState().cameraRenderState.pos;
        PoseStack pose = context.matrices();
        VertexConsumer buffer = context.consumers().getBuffer(RenderTypes.lightning()); // additive glow
        for (Ring r : RINGS) {
            float age = (now - r.start) / life;
            float grow = 1 - (1 - age) * (1 - age) * (1 - age); // fast at first, then gentle
            float fade = 1 - age * age;
            float radius = 0.2F + m.get("Radius") * 1.6F * grow;
            float width = m.get("Thickness");

            pose.pushPose();
            pose.translate(r.x - camera.x, r.y - camera.y, r.z - camera.z);
            // soft inner trail, bright rim, then a short halo outside
            band(buffer, pose, m, Math.max(0, radius - width * 4), radius - width, 0, 0.35F * fade);
            band(buffer, pose, m, radius - width, radius, 0.35F * fade, fade);
            band(buffer, pose, m, radius, radius + width * 1.5F, fade, 0);
            pose.popPose();
        }
    }

    private static void band(VertexConsumer buffer, PoseStack pose, Module m, float inner, float outer,
                             float innerAlpha, float outerAlpha) {
        inner = Math.max(0, inner);
        for (int i = 0; i < SEGMENTS; i++) {
            float a = Mth.TWO_PI * i / SEGMENTS;
            float b = Mth.TWO_PI * (i + 1) / SEGMENTS;
            // mirrored around the circle so the theme colours meet without a seam
            int ca = Theme.color(m.get("Color"), Math.min(i, SEGMENTS - i) / 8);
            int cb = Theme.color(m.get("Color"), Math.min(i + 1, SEGMENTS - i - 1) / 8);
            float[][] quad = {
                    {Mth.cos(a) * inner, Mth.sin(a) * inner}, {Mth.cos(a) * outer, Mth.sin(a) * outer},
                    {Mth.cos(b) * outer, Mth.sin(b) * outer}, {Mth.cos(b) * inner, Mth.sin(b) * inner}};
            int[] color = {Theme.alpha(ca, innerAlpha), Theme.alpha(ca, outerAlpha),
                    Theme.alpha(cb, outerAlpha), Theme.alpha(cb, innerAlpha)};
            // both windings, so it shows from above and below
            for (int k = 0; k < 4; k++) buffer.addVertex(pose.last(), quad[k][0], 0, quad[k][1]).setColor(color[k]);
            for (int k = 3; k >= 0; k--) buffer.addVertex(pose.last(), quad[k][0], 0, quad[k][1]).setColor(color[k]);
        }
    }
}
