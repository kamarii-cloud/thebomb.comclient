package com.thebomb.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import org.lwjgl.glfw.GLFW;

public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("thebombclient.json");

    public static boolean animations = true;
    public static boolean hudRight = false;
    public static int guiKey = GLFW.GLFW_KEY_RIGHT_SHIFT;

    private static class Entry {
        boolean enabled;
        int key = -1;
        int value;
        Module.Settings settings;
    }
    private static class Data {
        boolean animations = true;
        boolean hudRight;
        int guiKey = GLFW.GLFW_KEY_RIGHT_SHIFT;
        Map<String, Entry> modules = new HashMap<>();
    }

    public static void load() {
        if (!Files.exists(FILE)) return;
        try {
            Data d = GSON.fromJson(Files.readString(FILE), Data.class);
            if (d == null) return;
            animations = d.animations;
            hudRight = d.hudRight;
            if (d.guiKey >= -1) guiKey = d.guiKey;
            if (d.modules == null) return;
            for (Module m : Module.values()) {
                Entry e = d.modules.get(m.name());
                if (e == null) continue;
                m.enabled = e.enabled;
                m.key = e.key;
                m.value = e.value;
                if (e.settings != null) {
                    copySettings(e.settings, m.settings);
                } else if (m == Module.AIM) {
                    m.settings.range = Math.max(1, Math.min(64, e.value));
                } else if (m.valueName != null) {
                    m.settings.delayMs = Math.max(0, Math.min(5000, e.value));
                    m.settings.placeDelayMs = m.settings.delayMs;
                    m.settings.breakDelayMs = m.settings.delayMs;
                }
            }
        } catch (Exception ex) {
            System.err.println("[thebombclient] Bad config, using defaults: " + ex);
        }
    }

    public static void save() {
        Data d = new Data();
        d.animations = animations;
        d.hudRight = hudRight;
        d.guiKey = guiKey;
        for (Module m : Module.values()) {
            Entry e = new Entry();
            e.enabled = m.enabled;
            e.key = m.key;
            e.value = m.value;
            e.settings = m.settings;
            d.modules.put(m.name(), e);
        }
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(d));
        } catch (Exception ex) {
            System.err.println("[thebombclient] Could not save config: " + ex);
        }
    }

    private static void copySettings(Module.Settings source, Module.Settings target) {
        target.delayMs = source.delayMs;
        target.breakDelayMs = source.breakDelayMs;
        target.placeDelayMs = source.placeDelayMs;
        target.pearlDelayTicks = source.pearlDelayTicks;
        target.range = source.range;
        target.fov = source.fov;
        target.strength = source.strength;
        target.smoothing = source.smoothing;
        target.breachHeight = source.breachHeight;
        target.densityHeight = source.densityHeight;
        target.flightSpeed = source.flightSpeed;
        target.targetPlayers = source.targetPlayers;
        target.targetMobs = source.targetMobs;
        target.safeAnchor = source.safeAnchor;
        target.stopOnKill = source.stopOnKill;
        target.autoObsidian = source.autoObsidian;
        target.skipRail = source.skipRail;
        target.skipPower = source.skipPower;
        target.skipMinecart = source.skipMinecart;
        target.skipCharge = source.skipCharge;
        target.skipFire = source.skipFire;
        target.rightClick = source.rightClick;
        target.targetMode = source.targetMode == null ? Module.TargetMode.PLAYERS : source.targetMode;
        target.obsidianItem = source.obsidianItem == null ? Module.ObsidianItem.OBSIDIAN : source.obsidianItem;
    }
}
