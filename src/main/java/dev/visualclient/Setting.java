package dev.visualclient;

/** One customizable value. Numbers, switches, choices and colours all fit in a float. */
final class Setting {
    enum Type { TOGGLE, SLIDER, MODE, COLOR }

    final String name;
    final Type type;
    final float min, max, step;
    final String[] options;
    final float initial;
    float value;

    private Setting(String name, Type type, float min, float max, float step, float initial, String[] options) {
        this.name = name;
        this.type = type;
        this.min = min;
        this.max = max;
        this.step = step;
        this.initial = initial;
        this.value = initial;
        this.options = options;
    }

    static Setting toggle(String name, boolean on) {
        return new Setting(name, Type.TOGGLE, 0, 1, 1, on ? 1 : 0, null);
    }

    static Setting slider(String name, float min, float max, float step, float initial) {
        return new Setting(name, Type.SLIDER, min, max, step, initial, null);
    }

    static Setting mode(String name, int initial, String... options) {
        return new Setting(name, Type.MODE, 0, options.length - 1, 1, initial, options);
    }

    /** -1 follows the theme, 0 to 1 is a hue, 1.1 is white. */
    static Setting color(String name) {
        return new Setting(name, Type.COLOR, -0.1F, 1.1F, 0.01F, -0.1F, null);
    }

    void set(float v) {
        if (Float.isNaN(v)) return;
        v = Math.max(min, Math.min(max, v));
        value = Math.round((v - min) / step) * step + min;
    }

    String text() {
        if (type == Type.MODE) return options[Math.floorMod((int) value, options.length)];
        return step >= 1 ? Integer.toString(Math.round(value)) : String.format(java.util.Locale.ROOT, "%.2f", value);
    }
}
