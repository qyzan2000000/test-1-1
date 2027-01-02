package dev.visualclient;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Vector3f;

import java.io.DataInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/** Loads the smooth knife meshes made by tools/make_knives.py and draws them. */
final class KnifeMesh {
    private static final String[] MATERIALS = {"blade", "grip", "trim", "dark"};
    private static final int FLOATS = 8; // position, normal, uv
    private static final Map<String, float[]> CACHE = new HashMap<>();

    // Highlight comes from the upper left, as seen by the player
    private static final Vector3f LIGHT = new Vector3f(-0.35F, 0.6F, 0.72F).normalize();
    private static final Vector3f HALF = new Vector3f(LIGHT).add(0, 0, 1).normalize();

    private static float[] load(String name) {
        return CACHE.computeIfAbsent(name, n -> {
            Identifier id = Identifier.fromNamespaceAndPath("visualclient", "mesh/" + n + ".bin");
            try (DataInputStream in = new DataInputStream(
                    Minecraft.getInstance().getResourceManager().getResourceOrThrow(id).open())) {
                float[] data = new float[in.readInt() * 4 * FLOATS];
                for (int i = 0; i < data.length; i++) data[i] = in.readFloat();
                return data;
            } catch (FileNotFoundException e) {
                return new float[0]; // this part has no such material
            } catch (IOException e) {
                System.err.println("[visualclient] could not load " + id + ": " + e);
                return new float[0];
            }
        });
    }

    /** @param view turns the pose's normals back into "as the player sees it" directions */
    static void submit(String part, String skin, Matrix3f view, PoseStack pose,
                       SubmitNodeCollector collector, int light) {
        float[][] camo = skin.equals("gecko") ? Camouflage.colors() : null;
        for (String material : MATERIALS) {
            float[] data = load(part + "." + material);
            if (data.length == 0) continue;
            Identifier texture = Identifier.fromNamespaceAndPath(
                    "visualclient", "textures/knife/" + skin + "_" + material + ".png");
            collector.submitCustomGeometry(pose, RenderTypes.entityCutoutNoCull(texture), (entry, buffer) -> {
                Vector3f n = new Vector3f();
                // one matrix for the whole part, instead of two transforms for every corner
                Matrix3f turn = new Matrix3f(view).mul(entry.normal());
                for (int i = 0; i < data.length; i += FLOATS) {
                    turn.transform(data[i + 3], data[i + 4], data[i + 5], n).normalize();
                    if (n.z < -0.2F) n.negate();
                    float d = Math.max(0, n.dot(HALF));
                    float d4 = d * d * d * d;
                    float d12 = d4 * d4 * d4;
                    float shine = d12 * d12 * d4; // d to the 28th, without the slow Math.pow
                    float shade = Math.min(1, 0.52F + 0.38F * Math.max(0, n.dot(LIGHT)) + 0.7F * shine);
                    int c = (int) (shade * 255);
                    int r = c, g = c, b = c;
                    if (camo != null) {
                        // 0 at the ring end of the knife, 2 at the far end
                        float t = Mth.clamp((0.15F - data[i + 1]) / 0.75F, 0, 1) * 2;
                        int from = Math.min((int) t, 1);
                        float mix = t - from;
                        r = (int) Math.min(255, shade * 1.15F * Mth.lerp(mix, camo[from][0], camo[from + 1][0]));
                        g = (int) Math.min(255, shade * 1.15F * Mth.lerp(mix, camo[from][1], camo[from + 1][1]));
                        b = (int) Math.min(255, shade * 1.15F * Mth.lerp(mix, camo[from][2], camo[from + 1][2]));
                    }
                    buffer.addVertex(entry, data[i], data[i + 1], data[i + 2])
                            .setColor(r, g, b, 255)
                            .setUv(data[i + 6], data[i + 7])
                            .setOverlay(OverlayTexture.NO_OVERLAY)
                            .setLight(light)
                            .setNormal(0, 1, 0); // shading is done above
                }
            });
        }
    }
}
