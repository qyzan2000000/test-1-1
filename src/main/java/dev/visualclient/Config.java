package dev.visualclient;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Settings, saved to config/visualclient.json. */
public class Config {
    public boolean info = true;
    public boolean keystrokes = true;
    public boolean armor = true;
    public boolean crosshair = true;
    public boolean fullbright = false;
    public boolean clearWeather = false;
    public boolean hitParticles = true;
    public int color = 0;
    public int time = 0;
    public int sky = 0;
    public int fog = 0;
    public int knife = 2;
    public int skin = 7; // frost
    public boolean moduleList = true;
    public boolean targetHud = true;
    public boolean potions = true;
    public boolean lowHealth = true;
    public boolean jumpCircles = true;
    public boolean trail = false;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("visualclient.json");
    }

    public static Config load() {
        try {
            if (Files.exists(file())) {
                Config c = GSON.fromJson(Files.readString(file()), Config.class);
                if (c != null) return c;
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("[visualclient] could not read config: " + e);
        }
        return new Config();
    }

    public void save() {
        try {
            Files.writeString(file(), GSON.toJson(this));
        } catch (IOException e) {
            System.err.println("[visualclient] could not save config: " + e);
        }
    }
}
