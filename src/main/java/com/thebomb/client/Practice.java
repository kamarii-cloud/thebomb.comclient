package com.thebomb.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Vec3d;

/** Trainers only observe your input. The two actions run in singleplayer only. */
public final class Practice {
    static String status = "";
    private static long statusUntil, cueAt, lastAction, unloadedAt;
    private static boolean useWas, attackWas, cueDone, wasCharged;
    private static final int[] step = new int[3];
    private static final long[] start = new long[3];
    private static int pearlTicks = -1, oldSlot;

    static void message(String s) {
        status = s;
        statusUntil = System.currentTimeMillis() + 2500;
    }

    static String current() {
        return System.currentTimeMillis() < statusUntil ? status : "";
    }

    static void reset() {
        pearlTicks = -1;
        cueAt = 0;
        step[0] = step[1] = step[2] = 0;
    }

    static boolean onMob(MinecraftClient c) {
        return c.crosshairTarget instanceof EntityHitResult hit
                && hit.getEntity() instanceof LivingEntity
                && !(hit.getEntity() instanceof PlayerEntity);
    }

    /** Degrees between your crosshair and the closest non-player mob, or -1. */
    static double aimError(MinecraftClient c) {
        Vec3d eye = c.player.getEyePos();
        Vec3d look = c.player.getRotationVec(1f);
        double best = -1;
        for (Entity e : c.world.getEntities()) {
            if (!(e instanceof LivingEntity) || e instanceof PlayerEntity || !e.isAlive()) continue;
            if (c.player.distanceTo(e) > Module.AIM.value) continue;
            Vec3d to = e.getBoundingBox().getCenter().subtract(eye).normalize();
            double angle = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, look.dotProduct(to)))));
            if (best < 0 || angle < best) best = angle;
        }
        return best;
    }

    static void tick(MinecraftClient c) {
        boolean playing = c.currentScreen == null;
        boolean use = playing && c.options.useKey.isPressed();
        boolean attack = playing && c.options.attackKey.isPressed();
        boolean usePressed = use && !useWas;
        boolean attackPressed = attack && !attackWas;
        useWas = use;
        attackWas = attack;
        long now = System.currentTimeMillis();
        Item held = c.player.getMainHandStack().getItem();

        if (Module.TRIGGER.enabled) {
            if (onMob(c) && c.player.getAttackCooldownProgress(0f) >= 1f) {
                if (cueAt == 0) { cueAt = now + Module.TRIGGER.value; cueDone = false; }
                if (attackPressed && !cueDone) {
                    message(now < cueAt ? "Too early" : "Reaction " + (now - cueAt) + " ms");
                    cueDone = true;
                } else if (!cueDone && now >= cueAt) {
                    message("CLICK!");
                }
            } else {
                cueAt = 0;
            }
        }

        if (Module.CRYSTAL.enabled) {
            drill(0, Module.CRYSTAL, new boolean[] {
                    usePressed && held == Items.OBSIDIAN,
                    usePressed && held == Items.END_CRYSTAL,
                    attackPressed});
        }
        if (Module.ANCHOR.enabled) {
            drill(1, Module.ANCHOR, new boolean[] {
                    usePressed && held == Items.RESPAWN_ANCHOR,
                    usePressed && held == Items.GLOWSTONE,
                    usePressed && held != Items.GLOWSTONE && held != Items.RESPAWN_ANCHOR});
        }
        if (Module.CART.enabled) {
            drill(2, Module.CART, new boolean[] {
                    usePressed && held == Items.RAIL,
                    usePressed && held == Items.TNT_MINECART,
                    usePressed && (held == Items.BOW || held == Items.CROSSBOW)});
        }

        if (Module.XBOW.enabled && held == Items.CROSSBOW) {
            boolean charged = CrossbowItem.isCharged(c.player.getMainHandStack());
            if (wasCharged && !charged) unloadedAt = now;
            if (!wasCharged && charged && unloadedAt > 0) {
                result("Reload", now - unloadedAt, Module.XBOW.value);
                unloadedAt = 0;
            }
            wasCharged = charged;
        } else {
            wasCharged = false;
            unloadedAt = 0;
        }

        if (pearlTicks >= 0) {
            if (!c.isInSingleplayer() || c.currentScreen != null) {
                pearlTicks = -1;
            } else if (pearlTicks-- == 0) {
                if (select(c, Items.WIND_CHARGE)) c.interactionManager.interactItem(c.player, Hand.MAIN_HAND);
                c.player.getInventory().setSelectedSlot(oldSlot);
            }
        }
    }

    private static void drill(int i, Module m, boolean[] done) {
        long now = System.currentTimeMillis();
        if (step[i] > 0 && now - start[i] > 5000) step[i] = 0;
        if (!done[step[i]]) return;
        if (step[i] == 0) start[i] = now;
        if (++step[i] == done.length) {
            result(m.title, now - start[i], m.value);
            step[i] = 0;
        } else {
            message(m.title + " step " + step[i] + "/" + done.length);
        }
    }

    private static void result(String name, long ms, int goal) {
        message(name + ": " + ms + " ms" + (ms <= goal ? " - goal met!" : " (goal " + goal + ")"));
    }

    private static boolean select(MinecraftClient c, Item item) {
        for (int slot = 0; slot < 9; slot++) {
            if (c.player.getInventory().getStack(slot).isOf(item)) {
                c.player.getInventory().setSelectedSlot(slot);
                return true;
            }
        }
        message("Missing item in hotbar");
        return false;
    }

    static void action(MinecraftClient c, Module m) {
        if (!c.isInSingleplayer()) { message("Singleplayer only"); return; }
        long now = System.currentTimeMillis();
        if (pearlTicks >= 0 || now - lastAction < (m == Module.COBWEB ? m.value : 1000)) return;
        lastAction = now;
        oldSlot = c.player.getInventory().getSelectedSlot();
        if (m == Module.COBWEB) {
            if (c.crosshairTarget instanceof BlockHitResult hit && c.world.getBlockState(hit.getBlockPos()).isAir()) return;
            if (c.crosshairTarget instanceof BlockHitResult hit && select(c, Items.COBWEB)) {
                c.interactionManager.interactBlock(c.player, Hand.MAIN_HAND, hit);
                c.player.getInventory().setSelectedSlot(oldSlot);
            }
        } else if (select(c, Items.ENDER_PEARL)) {
            c.interactionManager.interactItem(c.player, Hand.MAIN_HAND);
            pearlTicks = Math.max(1, m.value / 50);
        }
    }
}
