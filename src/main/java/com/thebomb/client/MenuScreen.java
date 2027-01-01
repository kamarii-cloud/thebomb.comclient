package com.thebomb.client;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import java.util.ArrayList;
import java.util.List;

public class MenuScreen extends Screen {
    private static final int W = 150, ROW = 17;
    private record Zone(int x, int y, int w, int h, Module module, String type) {}
    private final List<Zone> zones = new ArrayList<>();
    private final float[] glow = new float[Module.values().length];
    private final long opened = System.currentTimeMillis();
    private Module expanded, binding;
    private boolean bindingGuiKey;
    private Zone draggedSlider;

    public MenuScreen() { super(Text.literal("thebomb.comclient")); }

    @Override
    public boolean shouldPause() { return false; }

    @Override
    public void render(DrawContext g, int mouseX, int mouseY, float delta) {
        zones.clear();
        float t = Config.animations ? Math.min(1f, (System.currentTimeMillis() - opened) / 180f) : 1f;
        int top = 30 + Math.round((1 - t) * (1 - t) * 25);
        int left = width / 2 - W - 4;
        g.drawCenteredTextWithShadow(textRenderer, "thebomb.comclient", width / 2, top - 22, 0xFFC77DFF);
        button(g, left, top - 12, W, "Animations: " + (Config.animations ? "on" : "off"), null, "anim");
        button(g, width / 2 + 4, top - 12, W, "HUD side: " + (Config.hudRight ? "right" : "left"), null, "side");
        button(g, width / 2 - W / 2, top + 4, W, "GUI key: "
                + keyName(Config.guiKey, bindingGuiKey), null, "guiKey");
        column(g, left, top + ROW + 4, true, mouseX, mouseY, delta);
        column(g, width / 2 + 4, top + ROW + 4, false, mouseX, mouseY, delta);
    }

    private void column(DrawContext g, int x, int y, boolean combat, int mx, int my, float delta) {
        g.fill(x, y, x + W, y + ROW, 0xF0201530);
        g.fill(x, y + ROW - 2, x + W, y + ROW, 0xFF8B3DFF);
        g.drawTextWithShadow(textRenderer, combat ? "Combat" : "Misc", x + 6, y + 4, 0xFFFFFFFF);
        y += ROW;
        for (Module m : Module.values()) {
            if (m.combat != combat) continue;
            float target = m.enabled ? 1f : 0f;
            int i = m.ordinal();
            glow[i] = Config.animations ? glow[i] + (target - glow[i]) * Math.min(1f, delta * 0.5f) : target;
            boolean hover = mx >= x && mx < x + W && my >= y && my < y + ROW;
            g.fill(x, y, x + W, y + ROW, hover ? 0xF02A2A33 : 0xF017171C);
            g.fill(x, y, x + 2 + Math.round(glow[i] * 3), y + ROW, m.enabled ? 0xFF8B3DFF : 0xFF44444C);
            g.drawTextWithShadow(textRenderer, m.title, x + 9, y + 4, m.enabled ? 0xFFD9B3FF : 0xFFBBBBBB);
            zones.add(new Zone(x, y, W, ROW, m, "row"));
            y += ROW;
            if (m != expanded) continue;
            String label = binding == m ? "Press a key (Del clears)" : "Key: " + keyName(m.key, false);
            button(g, x, y, W, label, m, "key");
            y += ROW;
            y = settings(g, x, y, m);
            button(g, x, y, W, "Reset module settings", m, "reset");
            y += ROW;
        }
    }

    private int settings(DrawContext g, int x, int y, Module m) {
        switch (m) {
            case MACE -> {
                y = slider(g, x, y, m, "delayMs", "Attack delay", 0, 1000);
                y = slider(g, x, y, m, "range", "Target range", 1, 6);
                y = slider(g, x, y, m, "breachHeight", "Breach height", 0.5, 5);
                y = slider(g, x, y, m, "densityHeight", "Density height", 0.5, 5);
                y = cycle(g, x, y, m, "targetMode", "Targets");
            }
            case TRIGGER -> {
                y = slider(g, x, y, m, "delayMs", "Attack delay", 0, 2000);
                y = slider(g, x, y, m, "range", "Attack range", 1, 8);
                y = cycle(g, x, y, m, "targetMode", "Targets");
            }
            case AIM -> {
                y = slider(g, x, y, m, "range", "Target range", 1, 64);
                y = slider(g, x, y, m, "fov", "FOV", 1, 180);
                y = slider(g, x, y, m, "strength", "Aim strength", 0.01, 1);
                y = slider(g, x, y, m, "smoothing", "Aim smoothing", 0.01, 1);
                y = cycle(g, x, y, m, "targetMode", "Targets");
            }
            case CRYSTAL -> {
                y = slider(g, x, y, m, "placeDelayMs", "Place delay", 0, 2000);
                y = slider(g, x, y, m, "breakDelayMs", "Break delay", 0, 2000);
                y = slider(g, x, y, m, "range", "Range", 1, 6);
                y = toggle(g, x, y, m, "autoObsidian", "Auto place obsidian");
                y = cycle(g, x, y, m, "obsidianItem", "Obsidian item");
                y = toggle(g, x, y, m, "stopOnKill", "Stop on kill");
                y = toggle(g, x, y, m, "rightClick", "Right-click placement");
                y = cycle(g, x, y, m, "targetMode", "Targets");
            }
            case ANCHOR -> {
                y = slider(g, x, y, m, "delayMs", "Action delay", 0, 2000);
                y = slider(g, x, y, m, "range", "Range", 1, 6);
                y = toggle(g, x, y, m, "safeAnchor", "Safe anchor");
                y = cycle(g, x, y, m, "targetMode", "Targets");
            }
            case CART -> {
                y = slider(g, x, y, m, "delayMs", "Sequence delay", 0, 3000);
                y = slider(g, x, y, m, "range", "Range", 1, 6);
                y = toggle(g, x, y, m, "skipRail", "Skip rail step");
                y = toggle(g, x, y, m, "skipPower", "Skip power step");
                y = toggle(g, x, y, m, "skipMinecart", "Skip minecart step");
            }
            case XBOW -> {
                y = slider(g, x, y, m, "delayMs", "Action delay", 0, 3000);
                y = slider(g, x, y, m, "range", "Target range", 1, 64);
                y = toggle(g, x, y, m, "skipCharge", "Skip charge step");
                y = toggle(g, x, y, m, "skipFire", "Skip fire step");
                y = cycle(g, x, y, m, "targetMode", "Targets");
            }
            case COBWEB -> y = slider(g, x, y, m, "delayMs", "Cooldown", 0, 5000);
            case PEARL -> y = slider(g, x, y, m, "pearlDelayTicks", "Wind charge delay (ticks)", 0, 5);
            case FLIGHT -> y = slider(g, x, y, m, "flightSpeed", "Flight speed", 0.1, 3);
            case ESP -> y = slider(g, x, y, m, "range", "Range", 1, 64);
            default -> {}
        }
        return y;
    }

    private int slider(DrawContext g, int x, int y, Module m, String id, String label, double min, double max) {
        String display = switch (id) {
            case "range" -> String.format("%.1f", m.settings.range);
            case "fov" -> String.format("%.0f", m.settings.fov);
            case "strength" -> String.format("%.2f", m.settings.strength);
            case "smoothing" -> String.format("%.2f", m.settings.smoothing);
            case "breachHeight" -> String.format("%.1f", m.settings.breachHeight);
            case "densityHeight" -> String.format("%.1f", m.settings.densityHeight);
            case "flightSpeed" -> String.format("%.1f", m.settings.flightSpeed);
            case "pearlDelayTicks" -> String.valueOf(m.settings.pearlDelayTicks);
            case "placeDelayMs" -> String.valueOf(m.settings.placeDelayMs);
            case "breakDelayMs" -> String.valueOf(m.settings.breakDelayMs);
            default -> String.valueOf(m.settings.delayMs);
        };
        g.fill(x, y, x + W, y + ROW, 0xF0231C2E);
        g.drawTextWithShadow(textRenderer, label + ": " + display, x + 7, y + 4, 0xFFCCCCCC);
        double value = sliderValue(m, id);
        double ratio = Math.max(0, Math.min(1, (value - min) / (max - min)));
        int trackLeft = x + 7, trackRight = x + W - 7, trackY = y + ROW - 3;
        g.fill(trackLeft, trackY, trackRight, trackY + 2, 0xFF55515F);
        g.fill(trackLeft, trackY, trackLeft + (int) ((trackRight - trackLeft) * ratio), trackY + 2, 0xFF8B3DFF);
        zones.add(new Zone(x, y, W, ROW, m, "slider:" + id + ":" + min + ":" + max));
        return y + ROW;
    }

    private int toggle(DrawContext g, int x, int y, Module m, String id, String label) {
        boolean value = id.equals("autoObsidian") ? m.settings.autoObsidian
                : id.equals("stopOnKill") ? m.settings.stopOnKill
                : id.equals("rightClick") ? m.settings.rightClick
                : id.equals("safeAnchor") ? m.settings.safeAnchor
                : id.equals("skipRail") ? m.settings.skipRail
                : id.equals("skipPower") ? m.settings.skipPower
                : id.equals("skipMinecart") ? m.settings.skipMinecart
                : id.equals("skipCharge") ? m.settings.skipCharge : m.settings.skipFire;
        button(g, x, y, W, label + ": " + (value ? "on" : "off"), m, "toggle:" + id);
        return y + ROW;
    }

    private int cycle(DrawContext g, int x, int y, Module m, String id, String label) {
        String value = id.equals("obsidianItem")
                ? m.settings.obsidianItem.name().toLowerCase().replace('_', ' ')
                : m.settings.targetMode.name().toLowerCase();
        button(g, x, y, W, label + ": " + value, m, "cycle:" + id);
        return y + ROW;
    }

    private String keyName(int key, boolean listening) {
        if (listening) return "press a key (Del clears)";
        return key < 0 ? "none" : InputUtil.Type.KEYSYM.createFromCode(key).getLocalizedText().getString();
    }

    private void button(DrawContext g, int x, int y, int w, String label, Module m, String type) {
        int h = m == null ? 14 : ROW;
        g.fill(x, y, x + w, y + h, 0xF0231C2E);
        g.drawTextWithShadow(textRenderer, label, x + 9, y + (h - 8) / 2, 0xFFCCCCCC);
        zones.add(new Zone(x, y, w, h, m, type));
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        for (Zone z : zones) {
            if (click.x() < z.x || click.x() >= z.x + z.w || click.y() < z.y || click.y() >= z.y + z.h) continue;
            boolean rightClick = click.button() == 1;
            Module m = z.module;
            switch (z.type) {
                case "anim" -> Config.animations = !Config.animations;
                case "side" -> Config.hudRight = !Config.hudRight;
                case "guiKey" -> bindingGuiKey = true;
                case "row" -> {
                    if (rightClick) expanded = expanded == m ? null : m;
                    else TheBombClient.toggle(client, m);
                    binding = null;
                    bindingGuiKey = false;
                }
                case "key" -> binding = m;
                case "reset" -> reset(m);
                default -> {}
            }
            if (z.type.startsWith("toggle:")) toggleSetting(m, z.type.substring(7));
            if (z.type.startsWith("cycle:")) {
                if (z.type.equals("cycle:obsidianItem")) m.settings.obsidianItem = m.settings.obsidianItem.next();
                else m.settings.targetMode = m.settings.targetMode.next();
            }
            if (z.type.startsWith("slider:")) {
                setSlider(m, z, click.x());
                draggedSlider = z;
            }
            Config.save();
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (button == 0 && draggedSlider != null) {
            setSlider(draggedSlider.module, draggedSlider, mouseX);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (draggedSlider != null) {
            draggedSlider = null;
            Config.save();
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (bindingGuiKey) {
            if (key == GLFW.GLFW_KEY_DELETE) Config.guiKey = -1;
            else if (key != GLFW.GLFW_KEY_ESCAPE) Config.guiKey = key;
            bindingGuiKey = false;
            Config.save();
            return true;
        }
        if (binding != null) {
            if (key == GLFW.GLFW_KEY_DELETE) binding.key = -1;
            else if (key != GLFW.GLFW_KEY_ESCAPE) binding.key = key;
            binding = null;
            Config.save();
            return true;
        }
        if (key == Config.guiKey) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    private double sliderValue(Module m, String id) {
        return switch (id) {
            case "range" -> m.settings.range;
            case "fov" -> m.settings.fov;
            case "strength" -> m.settings.strength;
            case "smoothing" -> m.settings.smoothing;
            case "breachHeight" -> m.settings.breachHeight;
            case "densityHeight" -> m.settings.densityHeight;
            case "flightSpeed" -> m.settings.flightSpeed;
            case "pearlDelayTicks" -> m.settings.pearlDelayTicks;
            case "placeDelayMs" -> m.settings.placeDelayMs;
            case "breakDelayMs" -> m.settings.breakDelayMs;
            default -> m.settings.delayMs;
        };
    }

    private void setSlider(Module m, Zone z, double mouseX) {
        String[] parts = z.type.split(":");
        String id = parts[1];
        double min = Double.parseDouble(parts[2]), max = Double.parseDouble(parts[3]);
        double value = min + Math.max(0, Math.min(1, (mouseX - z.x) / (double) z.w)) * (max - min);
        switch (id) {
            case "range" -> m.settings.range = Math.round(value * 10) / 10.0;
            case "fov" -> m.settings.fov = Math.round(value);
            case "strength" -> m.settings.strength = Math.round(value * 100) / 100.0;
            case "smoothing" -> m.settings.smoothing = Math.round(value * 100) / 100.0;
            case "breachHeight" -> m.settings.breachHeight = Math.round(value * 10) / 10.0;
            case "densityHeight" -> m.settings.densityHeight = Math.round(value * 10) / 10.0;
            case "flightSpeed" -> m.settings.flightSpeed = Math.round(value * 10) / 10.0;
            case "pearlDelayTicks" -> m.settings.pearlDelayTicks = (int) Math.round(value);
            case "placeDelayMs" -> m.settings.placeDelayMs = (int) Math.round(value);
            case "breakDelayMs" -> m.settings.breakDelayMs = (int) Math.round(value);
            default -> m.settings.delayMs = (int) Math.round(value);
        }
    }

    private void toggleSetting(Module m, String id) {
        switch (id) {
            case "autoObsidian" -> m.settings.autoObsidian = !m.settings.autoObsidian;
            case "stopOnKill" -> m.settings.stopOnKill = !m.settings.stopOnKill;
            case "rightClick" -> m.settings.rightClick = !m.settings.rightClick;
            case "safeAnchor" -> m.settings.safeAnchor = !m.settings.safeAnchor;
            case "skipRail" -> m.settings.skipRail = !m.settings.skipRail;
            case "skipPower" -> m.settings.skipPower = !m.settings.skipPower;
            case "skipMinecart" -> m.settings.skipMinecart = !m.settings.skipMinecart;
            case "skipCharge" -> m.settings.skipCharge = !m.settings.skipCharge;
            case "skipFire" -> m.settings.skipFire = !m.settings.skipFire;
            default -> {}
        }
    }

    private void reset(Module m) {
        m.value = m.defaultValue;
        m.settings.delayMs = m.defaultValue;
        m.settings.placeDelayMs = m.defaultValue;
        m.settings.breakDelayMs = m.defaultValue;
        m.settings.pearlDelayTicks = 2;
        m.settings.range = m == Module.AIM ? m.defaultValue : 4.5;
        m.settings.fov = 35;
        m.settings.strength = 0.18;
        m.settings.smoothing = 0.18;
        m.settings.breachHeight = 1.5;
        m.settings.densityHeight = 2.5;
        m.settings.flightSpeed = 0.6;
        m.settings.targetPlayers = true;
        m.settings.targetMobs = false;
        m.settings.safeAnchor = true;
        m.settings.stopOnKill = false;
        m.settings.autoObsidian = false;
        m.settings.skipRail = false;
        m.settings.skipPower = false;
        m.settings.skipMinecart = false;
        m.settings.skipCharge = false;
        m.settings.skipFire = false;
        m.settings.rightClick = true;
        m.settings.targetMode = Module.TargetMode.PLAYERS;
        m.settings.obsidianItem = Module.ObsidianItem.OBSIDIAN;
    }
}
