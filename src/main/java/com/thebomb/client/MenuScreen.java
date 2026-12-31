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
        column(g, left, top + 4, true, mouseX, mouseY, delta);
        column(g, width / 2 + 4, top + 4, false, mouseX, mouseY, delta);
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
            String name = m.key < 0 ? "none" : InputUtil.Type.KEYSYM.createFromCode(m.key).getLocalizedText().getString();
            String label = binding == m ? "Press a key (Del clears)" : (m.isAction() ? "Action key: " : "Toggle key: ") + name;
            button(g, x, y, W, label, m, "key");
            y += ROW;
            if (m.valueName != null) {
                button(g, x, y, W, m.valueName + ": " + m.value + "  [L+ R-]", m, "value");
                y += ROW;
            }
        }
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
                case "row" -> {
                    if (rightClick) expanded = expanded == m ? null : m;
                    else TheBombClient.toggle(client, m);
                    binding = null;
                }
                case "key" -> binding = m;
                case "value" -> m.value = Math.max(0, Math.min(5000, m.value + (rightClick ? -m.step() : m.step())));
                default -> {}
            }
            Config.save();
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (binding != null) {
            if (key == GLFW.GLFW_KEY_DELETE) binding.key = -1;
            else if (key != GLFW.GLFW_KEY_ESCAPE && key != GLFW.GLFW_KEY_RIGHT_SHIFT) binding.key = key;
            binding = null;
            Config.save();
            return true;
        }
        if (key == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }
}
