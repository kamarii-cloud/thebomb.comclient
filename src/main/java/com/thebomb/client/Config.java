package com.thebomb.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("thebombclient.json");

    public static boolean animations = true;
    public static boolean hudRight = false;

    private static class Entry { boolean enabled; int key; int value; }
    private static class Data {
        boolean animations = true;
        boolean hudRight;
        Map<String, Entry> modules = new HashMap<>();
    }

    public static void load() {
        if (!Files.exists(FILE)) return;
        try {
            Data d = GSON.fromJson(Files.readString(FILE), Data.class);
            animations = d.animations;
            hudRight = d.hudRight;
            for (Module m : Module.values()) {
                Entry e = d.modules.get(m.name());
                if (e == null) continue;
                m.enabled = e.enabled;
                m.key = e.key;
                m.value = e.value;
            }
        } catch (Exception ex) {
            System.err.println("[thebombclient] Bad config, using defaults: " + ex);
        }
    }

    public static void save() {
        Data d = new Data();
        d.animations = animations;
        d.hudRight = hudRight;
        for (Module m : Module.values()) {
            Entry e = new Entry();
            e.enabled = m.enabled;
            e.key = m.key;
            e.value = m.value;
            d.modules.put(m.name(), e);
        }
        try {
            Files.writeString(FILE, GSON.toJson(d));
        } catch (Exception ex) {
            System.err.println("[thebombclient] Could not save config: " + ex);
        }
    }
}
