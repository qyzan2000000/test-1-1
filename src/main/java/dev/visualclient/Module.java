package dev.visualclient;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** A feature that can be switched on, bound to a key and customized. */
final class Module {
    final String name;
    final String category;
    final String info;
    final List<Setting> settings = new ArrayList<>();
    boolean on;
    int key = -1;

    // HUD elements only: position as a fraction of the screen
    boolean hud;
    float x, y;
    Supplier<String> text;     // simple one-line readouts
    Hud.Painter painter;       // everything else

    Module(String category, String name, String info) {
        this.category = category;
        this.name = name;
        this.info = info;
    }

    Module with(Setting... more) {
        settings.addAll(List.of(more));
        return this;
    }

    Module enabled() {
        on = true;
        return this;
    }

    Setting setting(String name) {
        for (Setting s : settings) {
            if (s.name.equals(name)) return s;
        }
        throw new IllegalArgumentException(this.name + " has no setting " + name);
    }

    float get(String name) {
        return setting(name).value;
    }

    int pick(String name) {
        return Math.round(get(name));
    }

    boolean flag(String name) {
        return get(name) > 0.5F;
    }

    int color() {
        return Theme.color(get("Color"), 0);
    }
}
