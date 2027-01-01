package com.thebomb.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import java.util.ArrayDeque;

public final class Hud {
    private static final ArrayDeque<Long> left = new ArrayDeque<>(), right = new ArrayDeque<>();
    private static boolean leftWas, rightWas;

    static void render(DrawContext g, RenderTickCounter counter) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player == null || c.world == null || c.options.hudHidden) return;
        long now = System.currentTimeMillis();
        boolean l = c.options.attackKey.isPressed(), r = c.options.useKey.isPressed();
        if (l && !leftWas) left.add(now);
        if (r && !rightWas) right.add(now);
        leftWas = l;
        rightWas = r;
        while (!left.isEmpty() && now - left.peek() > 1000) left.poll();
        while (!right.isEmpty() && now - right.peek() > 1000) right.poll();

        int x = Config.hudRight ? g.getScaledWindowWidth() - 72 : 6;
        int y = 6;
        if (Module.KEYS.enabled) {
            key(g, c, "W", c.options.forwardKey, x + 22, y, 20);
            key(g, c, "A", c.options.leftKey, x, y + 18, 20);
            key(g, c, "S", c.options.backKey, x + 22, y + 18, 20);
            key(g, c, "D", c.options.rightKey, x + 44, y + 18, 20);
            key(g, c, "LMB", c.options.attackKey, x, y + 36, 31);
            key(g, c, "RMB", c.options.useKey, x + 33, y + 36, 31);
            key(g, c, "SPACE", c.options.jumpKey, x, y + 54, 64);
            y += 76;
        }
        if (Module.CPS.enabled) {
            text(g, c, "CPS " + left.size() + " | " + right.size(), x, y);
            y += 14;
        }
        if (Module.ARMOR.enabled) {
            for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                ItemStack stack = c.player.getEquippedStack(slot);
                if (stack.isEmpty()) continue;
                g.drawItem(stack, x, y);
                if (stack.getMaxDamage() > 0) text(g, c, String.valueOf(stack.getMaxDamage() - stack.getDamage()), x + 20, y + 4);
                y += 17;
            }
        }

        int cx = g.getScaledWindowWidth() / 2, cy = g.getScaledWindowHeight() / 2 + 14;
        if (Module.MACE.enabled && c.player.getMainHandStack().isOf(Items.MACE)) {
            boolean ready = c.player.fallDistance >= Math.max(
                    Module.MACE.settings.breachHeight, Module.MACE.settings.densityHeight) && !c.player.isOnGround();
            center(g, c, ready ? "SMASH WINDOW" : String.format("Fall %.1f", (double) c.player.fallDistance), cx, cy, ready ? 0xFFC77DFF : 0xFFAAAAAA);
            cy += 11;
        }
        if (Module.AIM.enabled) {
            double error = Practice.aimError(c);
            if (error >= 0) {
                center(g, c, String.format("Aim error %.1f deg", error), cx, cy, error < 3 ? 0xFF7CFF9B : 0xFFFFFFFF);
                cy += 11;
            }
        }
        center(g, c, Practice.current(), cx, cy, 0xFFC77DFF);
    }

    private static void key(DrawContext g, MinecraftClient c, String label, KeyBinding k, int x, int y, int w) {
        g.fill(x, y, x + w, y + 16, k.isPressed() ? 0xDD8B3DFF : 0x99101014);
        center(g, c, label, x + w / 2, y + 4, 0xFFFFFFFF);
    }

    private static void text(DrawContext g, MinecraftClient c, String s, int x, int y) {
        g.drawTextWithShadow(c.textRenderer, s, x, y, 0xFFFFFFFF);
    }

    private static void center(DrawContext g, MinecraftClient c, String s, int x, int y, int color) {
        g.drawTextWithShadow(c.textRenderer, s, x - c.textRenderer.getWidth(s) / 2, y, color);
    }
}
