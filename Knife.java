package dev.visualclient;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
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

/** Draws a custom knife in first person in place of a sword. */
public final class Knife {
    public static final String[] NAMES = {"Off", "Butterfly", "Karambit", "Dagger"};
    private static final long DURATION_MS = 1600;
    private static final Map<String, ItemStack> PARTS = new HashMap<>();
    private static long inspectStart;

    public static void inspect() {
        // Let a running animation finish instead of restarting it
        if (System.currentTimeMillis() - inspectStart > DURATION_MS) {
            inspectStart = System.currentTimeMillis();
        }
    }

    public static void stop() {
        inspectStart = 0;
    }

    private static ItemStack part(String name) {
        return PARTS.computeIfAbsent(name, n -> {
            ItemStack stack = new ItemStack(Items.STICK);
            stack.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath("visualclient", n));
            return stack;
        });
    }

    public static void render(ItemInHandRenderer renderer, AbstractClientPlayer player, HumanoidArm arm,
                              float swing, float equip, PoseStack pose, SubmitNodeCollector collector, int light) {
        int type = Math.floorMod(VisualClient.config.knife, NAMES.length);
        float p = (System.currentTimeMillis() - inspectStart) / (float) DURATION_MS;
        if (p < 0 || p > 1) p = 0;
        float ease = p * p * (3 - 2 * p);
        float lift = Mth.sin(p * Mth.PI); // 0 -> 1 -> 0
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        float slash = Mth.sin(Mth.sqrt(swing) * Mth.PI);

        pose.pushPose();
        pose.translate(side * (0.56F - 0.2F * lift - 0.25F * slash),
                -0.42F - equip * 0.6F + 0.12F * lift, -0.72F);
        pose.mulPose(Axis.XP.rotationDegrees(-60 * slash));
        pose.mulPose(Axis.YP.rotationDegrees(side * -15));
        pose.mulPose(Axis.ZP.rotationDegrees(side * (20 + 25 * slash)));
        pose.scale(0.6F, 0.6F, 0.6F);

        if (type == 1) {
            // Balisong: one handle flips twice around the pivot while the other fans out
            pose.mulPose(Axis.ZP.rotationDegrees(side * 45 * Mth.sin(p * Mth.TWO_PI)));
            draw(renderer, player, "bali_blade", side * 55 * lift * Mth.sin(p * Mth.PI * 4), pose, collector, light);
            draw(renderer, player, "bali_handle_a", side * -140 * Mth.sin(p * Mth.TWO_PI) * lift, pose, collector, light);
            draw(renderer, player, "bali_handle_b", side * 720 * ease, pose, collector, light);
        } else if (type == 2) {
            // Karambit: spin around the finger ring near the bottom of the model
            float ring = (1.7F - 8F) / 16F;
            pose.translate(0, ring, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(side * -1080 * ease));
            pose.translate(0, -ring, 0);
            draw(renderer, player, "karambit", 0, pose, collector, light);
        } else {
            // Dagger: toss, tumble, catch
            pose.translate(0, 0.6F * lift, 0);
            pose.mulPose(Axis.XP.rotationDegrees(-720 * ease));
            draw(renderer, player, "dagger", 0, pose, collector, light);
        }
        pose.popPose();
    }

    private static void draw(ItemInHandRenderer renderer, AbstractClientPlayer player, String name, float angle,
                             PoseStack pose, SubmitNodeCollector collector, int light) {
        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(angle));
        renderer.renderItem(player, part(name), ItemDisplayContext.NONE, pose, collector, light);
        pose.popPose();
    }
}
