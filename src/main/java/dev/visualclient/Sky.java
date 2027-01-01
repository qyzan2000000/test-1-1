package dev.visualclient;

import net.minecraft.util.ARGB;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributes;

/** Sky, fog and cloud overrides. Only changes what your client draws. */
public final class Sky {
    private static int shade(Module m, float alpha) {
        int c = m.color();
        float k = 1 - m.get("Darkness");
        return ARGB.color((int) (alpha * 255), (int) (ARGB.red(c) * k), (int) (ARGB.green(c) * k), (int) (ARGB.blue(c) * k));
    }

    public static Object override(EnvironmentAttribute<?> attribute, Object original) {
        if (attribute == EnvironmentAttributes.SKY_COLOR) {
            Module m = Modules.get("Sky Color");
            if (m != null && m.on) return shade(m, 1);
        } else if (attribute == EnvironmentAttributes.FOG_COLOR) {
            Module m = Modules.get("Fog Color");
            if (m != null && m.on) return shade(m, 1);
        } else if (attribute == EnvironmentAttributes.CLOUD_COLOR) {
            Module m = Modules.get("Cloud Color");
            if (m != null && m.on) return Theme.alpha(m.color(), m.get("Opacity"));
        } else if (attribute == EnvironmentAttributes.SUNRISE_SUNSET_COLOR) {
            Module m = Modules.get("Sunset Glow");
            if (m != null && m.on) return Theme.alpha(m.color(), m.get("Strength"));
        } else if (attribute == EnvironmentAttributes.STAR_BRIGHTNESS) {
            Module m = Modules.get("Stars");
            if (m != null && m.on) return m.get("Brightness");
        } else if (attribute == EnvironmentAttributes.FOG_START_DISTANCE) {
            Module m = Modules.get("Fog Distance");
            if (m != null && m.on) return m.get("Start");
        } else if (attribute == EnvironmentAttributes.FOG_END_DISTANCE) {
            Module m = Modules.get("Fog Distance");
            if (m != null && m.on) return Math.max(m.get("End"), m.get("Start") + 4);
        }
        return original;
    }
}
