package dev.visualclient;

import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

final class Theme {
    static final String[] NAMES = {"Violet", "Ocean", "Candy", "Mint", "Ember", "Gold", "Mono", "Rainbow"};
    private static final int[][] PAIRS = {
            {0xFF7C5CFF, 0xFFB36BFF}, {0xFF2F9BFF, 0xFF4FE3FF}, {0xFFFF5FA2, 0xFFB36BFF},
            {0xFF35E0A1, 0xFF4FD8FF}, {0xFFFF4D4D, 0xFFFFAA33}, {0xFFFFC83D, 0xFFFFE9A0},
            {0xFFE8E8F0, 0xFF8890A8}};

    /** The moving theme colour; offset shifts the wave along a list. */
    static int accent(int offset) {
        Module theme = Modules.get("Theme");
        int pick = theme.pick("Palette");
        float t = (System.currentTimeMillis() % 100000) / 1000F * theme.get("Speed");
        if (pick >= PAIRS.length) return 0xFF000000 | Mth.hsvToRgb((t * 0.15F + offset * 0.04F) % 1F, 0.6F, 1F);
        float wave = (Mth.sin(t * 2F + offset * 0.4F) + 1) / 2;
        return ARGB.srgbLerp(wave, PAIRS[pick][0], PAIRS[pick][1]);
    }

    static int color(float setting, int offset) {
        if (setting < -0.05F) return accent(offset);
        if (setting > 1.05F) return 0xFFFFFFFF;
        return 0xFF000000 | Mth.hsvToRgb(Mth.clamp(setting, 0, 0.999F), 0.75F, 1F);
    }

    static int alpha(int color, float alpha) {
        return (color & 0xFFFFFF) | (Mth.clamp((int) (alpha * 255), 0, 255) << 24);
    }
}
