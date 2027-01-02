package dev.visualclient;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static dev.visualclient.Setting.color;
import static dev.visualclient.Setting.mode;
import static dev.visualclient.Setting.slider;
import static dev.visualclient.Setting.toggle;

/** Every feature, plus saving and loading. */
final class Modules {
    static final String[] CATEGORIES = {"HUD", "Visuals", "Effects", "World", "Knife", "Client"};
    private static final Map<String, Module> ALL = new LinkedHashMap<>();
    static final String[] PARTICLES = {"Sparkle", "Crit", "Magic", "Hearts", "Flame", "Soul fire", "Petals",
            "Fireflies", "Snow", "Ash", "Happy", "Notes", "Totem", "Portal"};
    static final String[] SOUNDS = {"Click", "Pling", "Orb", "Chime", "Arrow", "Anvil"};

    static Module get(String name) {
        return ALL.get(name);
    }

    static boolean on(String name) {
        return ALL.get(name).on;
    }

    static List<Module> all() {
        return new ArrayList<>(ALL.values());
    }

    private static Module add(String category, String name, String info) {
        Module m = new Module(category, name, info);
        ALL.put(name, m);
        return m;
    }

    private static Module hud(String name, String info, float x, float y) {
        Module m = add("HUD", name, info);
        m.hud = true;
        m.x = x;
        m.y = y;
        return m.with(slider("Scale", 0.5F, 2.5F, 0.05F, 1), toggle("Background", true), color("Color"));
    }

    static {
        // ---- HUD (the first three numbers of each: scale, background, colour)
        float left = 0.005F;
        hud("Watermark", "Client name tag", 0.42F, 0.01F).enabled();
        hud("FPS", "Frames per second", left, 0.02F).enabled();
        hud("Ping", "Server latency", left, 0.08F).enabled();
        hud("Coordinates", "Your position", left, 0.93F).enabled().with(toggle("Decimals", false));
        hud("Nether Coords", "Matching position in the other dimension", left, 0.87F);
        hud("Direction", "Which way you face", left, 0.14F);
        hud("Rotation", "Yaw and pitch", left, 0.20F);
        hud("Speed", "Blocks per second", left, 0.26F);
        hud("Clock", "Real time", left, 0.32F).with(toggle("Seconds", false), toggle("24 hour", true));
        hud("Session", "Time played", left, 0.38F);
        hud("Memory", "Java memory in use", left, 0.44F);
        hud("Biome", "Current biome", left, 0.50F);
        hud("Light Level", "Brightness at your feet", left, 0.56F);
        hud("Day Counter", "World day", left, 0.62F);
        hud("Server", "Server address", left, 0.68F);
        hud("CPS", "Clicks per second", 0.25F, 0.93F);
        hud("Combo", "Hits in a row", 0.53F, 0.40F);
        hud("Health", "Health as a number", 0.38F, 0.82F);
        hud("Food", "Hunger and saturation", 0.55F, 0.82F);
        hud("XP Level", "Experience level", 0.48F, 0.76F);
        hud("Held Item", "Item name and durability", 0.70F, 0.93F);
        hud("Totems", "Totems carried", 0.92F, 0.70F);
        hud("Arrows", "Arrows carried", 0.92F, 0.76F);
        hud("Blocks", "Blocks in your hand stack", 0.53F, 0.55F);
        hud("Durability Alert", "Warns before your tool breaks", 0.40F, 0.25F)
                .enabled().with(slider("Percent", 5, 50, 1, 10));
        hud("Keystrokes", "Shows your keys", 0.01F, 0.66F).enabled().with(toggle("Mouse", true), toggle("Space", true));
        hud("Armor HUD", "Armour and durability", 0.955F, 0.40F).enabled().with(toggle("Horizontal", false));
        hud("Potions", "Active effects", 0.005F, 0.74F).enabled();
        hud("Inventory", "Peek at your inventory", 0.62F, 0.72F);
        hud("Compass", "Compass strip", 0.38F, 0.08F);
        hud("Target HUD", "Who you are looking at", 0.54F, 0.58F).enabled();
        hud("Module List", "Lists what is on", 0.995F, 0.02F).enabled().with(toggle("Side bar", true));

        // ---- Visuals (drawn on the screen)
        add("Visuals", "Crosshair", "Custom crosshair").enabled().with(mode("Style", 0, "Cross", "Dot", "Circle", "T", "X"),
                slider("Size", 1, 14, 1, 5), slider("Gap", 0, 8, 1, 2), slider("Thickness", 1, 4, 1, 1),
                toggle("Dot", true), color("Color"));
        add("Visuals", "Hit Marker", "X on hit").enabled().with(slider("Size", 3, 14, 1, 7),
                slider("Time", 80, 600, 20, 180), color("Color"));
        add("Visuals", "Low Health", "Pulsing red edges").enabled().with(slider("Hearts", 1, 8, 0.5F, 3),
                slider("Strength", 0.1F, 1, 0.05F, 0.4F));
        add("Visuals", "Damage Flash", "Flash when you are hurt").with(slider("Strength", 0.1F, 1, 0.05F, 0.35F), color("Color"));
        add("Visuals", "Vignette", "Darkened corners").with(slider("Strength", 0.1F, 1, 0.05F, 0.5F));
        add("Visuals", "Screen Tint", "Colour filter").with(slider("Strength", 0.02F, 0.5F, 0.01F, 0.1F), color("Color"));
        add("Visuals", "Cinema Bars", "Movie black bars").with(slider("Height", 0.03F, 0.2F, 0.01F, 0.1F));
        add("Visuals", "Speed Lines", "Streaks while sprinting").with(slider("Amount", 8, 60, 1, 24), color("Color"));
        add("Visuals", "Zoom", "Hold C to zoom").enabled().with(slider("Amount", 1.5F, 10, 0.5F, 4), toggle("Smooth", true));
        add("Visuals", "Fullbright", "See in the dark");
        add("Visuals", "Custom FOV", "Wider than Quake Pro (110)").with(slider("FOV", 30, 170, 1, 130));

        // ---- Effects (particles and sounds)
        add("Effects", "Hit Particles", "Burst when you hit").enabled().with(mode("Type", 1, PARTICLES), slider("Amount", 2, 40, 1, 12));
        add("Effects", "Kill Effect", "Burst when your target dies").enabled().with(mode("Type", 12, PARTICLES), slider("Amount", 10, 120, 5, 50));
        add("Effects", "Hit Sound", "Sound on hit").with(mode("Sound", 4, SOUNDS), slider("Volume", 0.1F, 1, 0.05F, 0.6F), slider("Pitch", 0.5F, 2, 0.05F, 1));
        add("Effects", "Kill Sound", "Sound on kill").with(mode("Sound", 3, SOUNDS), slider("Volume", 0.1F, 1, 0.05F, 0.8F), slider("Pitch", 0.5F, 2, 0.05F, 1));
        add("Effects", "Jump Circles", "Glowing ring when you jump").enabled().with(slider("Radius", 0.3F, 2, 0.1F, 0.9F),
                slider("Thickness", 0.02F, 0.2F, 0.01F, 0.07F), slider("Seconds", 0.3F, 2.5F, 0.1F, 0.9F), color("Color"));
        add("Effects", "Trail", "Particles behind you").with(mode("Type", 0, PARTICLES), slider("Amount", 1, 6, 1, 1));
        add("Effects", "Halo", "Ring over your head (third person)").with(mode("Type", 0, PARTICLES), slider("Radius", 0.2F, 1, 0.05F, 0.4F));
        add("Effects", "Aura", "Particles around you").with(mode("Type", 13, PARTICLES), slider("Amount", 1, 10, 1, 2));
        add("Effects", "Footsteps", "Puffs where you walk").with(mode("Type", 9, PARTICLES));
        add("Effects", "Ambience", "Weather of your choice").with(mode("Type", 6, PARTICLES), slider("Amount", 1, 20, 1, 4), slider("Range", 4, 24, 1, 12));

        // ---- World (only what you see)
        add("World", "Time Changer", "Pick the time of day").with(slider("Time", 0, 23999, 100, 13000), toggle("Cycle", false), slider("Speed", 1, 100, 1, 10));
        add("World", "Clear Weather", "No rain or thunder");
        add("World", "Fake Rain", "Rain when you want it").with(slider("Amount", 0.1F, 1, 0.05F, 1), toggle("Thunder", false));
        add("World", "Sky Color", "Recolour the sky").with(color("Color"), slider("Darkness", 0, 1, 0.05F, 0.2F));
        add("World", "Fog Color", "Recolour the fog").with(color("Color"), slider("Darkness", 0, 1, 0.05F, 0.2F));
        add("World", "Fog Distance", "How far you see").with(slider("Start", 0, 128, 2, 24), slider("End", 16, 512, 8, 160));
        add("World", "Cloud Color", "Recolour clouds").with(color("Color"), slider("Opacity", 0.1F, 1, 0.05F, 0.8F));
        add("World", "Stars", "Stars at any time").with(slider("Brightness", 0, 1, 0.05F, 1));
        add("World", "Sunset Glow", "Recolour sunrise and sunset").with(color("Color"), slider("Strength", 0.1F, 1, 0.05F, 0.8F));

        // ---- Knife
        add("Knife", "Custom Knife", "Replaces swords in your view").enabled().with(
                mode("Model", 1, "Butterfly", "Karambit", "Dagger"),
                mode("Finish", 0, Knife.SKINS), slider("Size", 0.5F, 1.6F, 0.05F, 1),
                slider("Move X", -0.4F, 0.4F, 0.02F, 0), slider("Move Y", -0.4F, 0.4F, 0.02F, 0),
                slider("Tilt", -90, 90, 5, 0), slider("Inspect speed", 0.5F, 2.5F, 0.1F, 1),
                toggle("Show arm", true), toggle("Stay bright", true));
        add("Knife", "Knife Slash", "Glowing cut on every swing").enabled().with(slider("Size", 0.5F, 1.6F, 0.05F, 1),
                slider("Seconds", 0.15F, 0.8F, 0.05F, 0.3F), toggle("Sound", true));
        add("Knife", "Auto Inspect", "Inspects now and then while idle").with(slider("Every seconds", 4, 60, 1, 12));
        add("Knife", "Click Inspect", "Right-click to inspect").enabled();

        // ---- Client
        add("Client", "Theme", "Colours of menu and HUD").enabled().with(mode("Palette", 0, Theme.NAMES), slider("Speed", 0, 3, 0.1F, 1));
        add("Client", "Smooth Text", "Clean font in menu and HUD").enabled();
        add("Client", "Menu Sounds", "Clicks in this menu").enabled();
        add("Client", "Notifications", "Pop-up when a feature toggles").enabled().with(slider("Seconds", 1, 6, 0.5F, 2));
        add("Client", "Menu Dim", "Darkness behind the menu").enabled().with(slider("Strength", 0, 0.9F, 0.05F, 0.4F));
    }

    // ---- saving
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("visualclient-v2.json");
    }

    static void load() {
        try {
            if (!Files.exists(file())) return;
            JsonObject root = JsonParser.parseString(Files.readString(file())).getAsJsonObject();
            for (Module m : ALL.values()) {
                JsonObject o = root.getAsJsonObject(m.name);
                if (o == null) continue;
                if (o.has("on")) m.on = o.get("on").getAsBoolean();
                if (o.has("key")) m.key = o.get("key").getAsInt();
                if (o.has("x")) m.x = o.get("x").getAsFloat();
                if (o.has("y")) m.y = o.get("y").getAsFloat();
                for (Setting s : m.settings) {
                    JsonElement v = o.get(s.name);
                    if (v != null) s.set(v.getAsFloat());
                }
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("[visualclient] could not read config: " + e);
        }
    }

    static void save() {
        JsonObject root = new JsonObject();
        for (Module m : ALL.values()) {
            JsonObject o = new JsonObject();
            o.addProperty("on", m.on);
            o.addProperty("key", m.key);
            if (m.hud) {
                o.addProperty("x", m.x);
                o.addProperty("y", m.y);
            }
            for (Setting s : m.settings) o.addProperty(s.name, s.value);
            root.add(m.name, o);
        }
        try {
            Files.writeString(file(), GSON.toJson(root));
        } catch (IOException e) {
            System.err.println("[visualclient] could not save config: " + e);
        }
    }
}
