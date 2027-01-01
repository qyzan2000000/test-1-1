package dev.visualclient;

import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributes;

/** Sky presets and fog levels. Only changes what your client draws. */
public final class Sky {
    public static final String[] SKIES = {"Server", "Golden hour", "Midnight", "Aurora", "Vaporwave", "Blood moon"};
    //                                    sky       fog       clouds    stars
    private static final int[][] COLORS = {
            {0x5B7FB8, 0xF2A46B, 0xFFC9A0},
            {0x050818, 0x0B1026, 0x1C2340},
            {0x06222E, 0x123F45, 0x2E6B66},
            {0x3A1C71, 0xD76D9E, 0xF5B5D8},
            {0x1A0305, 0x3D0A0E, 0x5C1A1E},
    };
    private static final float[] STARS = {0.0F, 1.0F, 0.8F, 0.3F, 0.6F};

    public static final String[] FOGS = {"Server", "None", "Light haze", "Misty", "Thick"};
    private static final float[] FOG_START = {10000F, 48F, 16F, 2F};
    private static final float[] FOG_END = {20000F, 256F, 112F, 40F};

    public static Object override(EnvironmentAttribute<?> attribute, Object original) {
        Config c = VisualClient.config;
        if (c == null) return original;

        int sky = Math.floorMod(c.sky, SKIES.length) - 1;
        if (sky >= 0) {
            if (attribute == EnvironmentAttributes.SKY_COLOR) return 0xFF000000 | COLORS[sky][0];
            if (attribute == EnvironmentAttributes.FOG_COLOR) return 0xFF000000 | COLORS[sky][1];
            if (attribute == EnvironmentAttributes.CLOUD_COLOR) return 0xCC000000 | COLORS[sky][2];
            if (attribute == EnvironmentAttributes.STAR_BRIGHTNESS) return STARS[sky];
        }

        int fog = Math.floorMod(c.fog, FOGS.length) - 1;
        if (fog >= 0) {
            if (attribute == EnvironmentAttributes.FOG_START_DISTANCE) return FOG_START[fog];
            if (attribute == EnvironmentAttributes.FOG_END_DISTANCE) return FOG_END[fog];
        }
        return original;
    }
}
