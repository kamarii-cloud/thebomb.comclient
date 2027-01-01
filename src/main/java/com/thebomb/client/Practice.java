package com.thebomb.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Vec3d;

/** Gameplay modules. Existing Module, Config, HUD and keybind APIs are preserved. */
public final class Practice {
    private static String status = "";
    private static long statusUntil, lastAttack, lastAction;
    private static int pearlTicks = -1, oldSlot = -1;

    static void message(String text) {
        status = text;
        statusUntil = System.currentTimeMillis() + 2500;
    }

    static String current() {
        return System.currentTimeMillis() < statusUntil ? status : "";
    }

    static void reset() {
        pearlTicks = -1;
        oldSlot = -1;
        lastAttack = 0;
    }

    /** Kept for compatibility with the existing HUD. */
    static double aimError(MinecraftClient c) {
        if (c.player == null || c.world == null) return -1;
        Vec3d eye = c.player.getEyePos();
        Vec3d look = c.player.getRotationVec(1f);
        double best = -1;
        for (Entity e : c.world.getEntities()) {
            if (!(e instanceof LivingEntity) || e instanceof PlayerEntity || !e.isAlive()) continue;
            if (c.player.distanceTo(e) > Module.AIM.value) continue;
            Vec3d delta = e.getBoundingBox().getCenter().subtract(eye);
            if (delta.lengthSquared() < 0.0001) continue;
            double angle = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, look.dotProduct(delta.normalize())))));
            if (best < 0 || angle < best) best = angle;
        }
        return best;
    }

    static void tick(MinecraftClient c) {
        if (c.player == null || c.world == null || c.interactionManager == null) { reset(); return; }
        if (c.currentScreen != null) return;

        // TriggerBot: performs an attack on a non-player living entity under the crosshair.
        // The existing TRIGGER.value is a minimum interval in milliseconds.
        if (Module.TRIGGER.enabled && c.crosshairTarget instanceof EntityHitResult hit
                && hit.getEntity() instanceof LivingEntity target
                && !(target instanceof PlayerEntity) && target.isAlive()
                && c.player.getAttackCooldownProgress(0f) >= 1f
                && c.player.distanceTo(target) <= 3.0) {
            long now = System.currentTimeMillis();
            if (now - lastAttack >= Math.max(50, Module.TRIGGER.value)) {
                c.interactionManager.attackEntity(c.player, target);
                c.player.swingHand(Hand.MAIN_HAND);
                lastAttack = now;
            }
        }

        // Finish a previously started pearl -> wind charge action.
        if (pearlTicks >= 0) {
            if (pearlTicks-- == 0) {
                if (select(c, Items.WIND_CHARGE)) {
                    c.interactionManager.interactItem(c.player, Hand.MAIN_HAND);
                    c.player.swingHand(Hand.MAIN_HAND);
                }
                restore(c);
                pearlTicks = -1;
            }
        }
    }

    private static boolean select(MinecraftClient c, Item item) {
        for (int slot = 0; slot < 9; slot++) {
            if (c.player.getInventory().getStack(slot).isOf(item)) {
                c.player.getInventory().setSelectedSlot(slot);
                return true;
            }
        }
        message("Missing " + item.getName().getString() + " in hotbar");
        return false;
    }

    private static void restore(MinecraftClient c) {
        if (oldSlot >= 0 && oldSlot < 9) c.player.getInventory().setSelectedSlot(oldSlot);
        oldSlot = -1;
    }

    static void action(MinecraftClient c, Module m) {
        if (c.player == null || c.world == null || c.interactionManager == null || c.currentScreen != null) return;
        if (pearlTicks >= 0) return;
        long now = System.currentTimeMillis();
        if (now - lastAction < Math.max(100, m == Module.COBWEB ? m.value : 250)) return;
        if (m == Module.COBWEB) {
            if (!(c.crosshairTarget instanceof BlockHitResult hit)) return;
            oldSlot = c.player.getInventory().getSelectedSlot();
            if (!select(c, Items.COBWEB)) { oldSlot = -1; return; }
            c.interactionManager.interactBlock(c.player, Hand.MAIN_HAND, hit);
            c.player.swingHand(Hand.MAIN_HAND);
            restore(c);
            lastAction = now;
        } else if (m == Module.PEARL) {
            int pearl = -1, charge = -1;
            for (int i = 0; i < 9; i++) {
                if (c.player.getInventory().getStack(i).isOf(Items.ENDER_PEARL)) pearl = i;
                if (c.player.getInventory().getStack(i).isOf(Items.WIND_CHARGE)) charge = i;
            }
            if (pearl < 0 || charge < 0) { message("Need pearl and wind charge in hotbar"); return; }
            oldSlot = c.player.getInventory().getSelectedSlot();
            c.player.getInventory().setSelectedSlot(pearl);
            c.interactionManager.interactItem(c.player, Hand.MAIN_HAND);
            c.player.swingHand(Hand.MAIN_HAND);
            pearlTicks = Math.max(0, Math.min(5, m.value / 50));
            lastAction = now;
        }
    }
}
