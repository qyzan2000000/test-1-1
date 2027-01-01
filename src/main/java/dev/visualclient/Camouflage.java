package dev.visualclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Colours for the gecko finish, picked up from whatever you are looking at. */
final class Camouflage {
    // Looking a bit above, straight ahead and a bit below: these paint the knife top to bottom
    private static final float[] PITCH = {-9, 0, 9};
    private static final float[][] target = new float[3][3];
    private static final float[][] shown = new float[3][3];
    private static long lastFrame;

    static void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        Vec3 eye = p.getEyePosition();
        for (int i = 0; i < PITCH.length; i++) {
            float pitch = Mth.clamp(p.getXRot() + PITCH[i], -90, 90);
            Vec3 end = eye.add(Vec3.directionFromRotation(pitch, p.getYRot()).scale(64));
            BlockHitResult hit = mc.level.clip(new ClipContext(eye, end,
                    ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, p));
            int rgb;
            if (hit.getType() == HitResult.Type.MISS) {
                rgb = mc.gameRenderer.getMainCamera().attributeProbe().getValue(EnvironmentAttributes.SKY_COLOR, 1F);
            } else {
                BlockPos pos = hit.getBlockPos();
                BlockState state = mc.level.getBlockState(pos);
                int tint = mc.getBlockColors().getColor(state, mc.level, pos, 0); // grass, leaves, water
                rgb = tint != -1 ? tint : state.getMapColor(mc.level, pos).col;
            }
            target[i][0] = (rgb >> 16) & 255;
            target[i][1] = (rgb >> 8) & 255;
            target[i][2] = rgb & 255;
        }
    }

    /** A snapshot of the colours, easing toward the newest ones so they melt into each other. */
    static float[][] colors() {
        long now = System.nanoTime();
        float step = Mth.clamp((now - lastFrame) / 250_000_000F, 0, 1);
        lastFrame = now;
        float[][] copy = new float[3][3];
        for (int i = 0; i < 3; i++) {
            for (int c = 0; c < 3; c++) {
                shown[i][c] = Mth.lerp(step, shown[i][c], target[i][c]);
                copy[i][c] = shown[i][c];
            }
        }
        return copy;
    }
}
