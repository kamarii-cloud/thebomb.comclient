package com.thebomb.client;

import net.minecraft.block.Blocks;
import net.minecraft.block.PoweredRailBlock;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;

/** Gameplay modules. Existing Module, Config, HUD and keybind APIs are preserved. */
public final class Practice {
    private static String status = "";
    private static long statusUntil, lastAttack, lastAction, lastCrystalPlace, lastCrystalBreak;
    private static long lastAnchor, lastCart, lastXbow, xbowChargeStarted;
    private static int pearlTicks = -1, oldSlot = -1, maceOldSlot = -1, xbowOldSlot = -1;
    private static int cartStep;
    private static BlockPos cartRailPos;
    private static boolean cartSequenceActive, xbowSequenceActive, previousUsePressed;
    private static boolean crystalHadTarget;
    private static World glowWorld;
    private static final Map<PlayerEntity, Boolean> previousGlow = new IdentityHashMap<>();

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
        maceOldSlot = -1;
        xbowOldSlot = -1;
        lastAttack = 0;
        lastCrystalPlace = 0;
        lastCrystalBreak = 0;
        lastAnchor = 0;
        lastCart = 0;
        lastXbow = 0;
        xbowChargeStarted = 0;
        cartSequenceActive = false;
        cartStep = 0;
        cartRailPos = null;
        xbowSequenceActive = false;
        crystalHadTarget = false;
        clearGlow();
        glowWorld = null;
    }

    /** Kept for compatibility with the existing HUD. */
    static double aimError(MinecraftClient c) {
        if (c.player == null || c.world == null) return -1;
        Vec3d eye = c.player.getEyePos();
        Vec3d look = c.player.getRotationVec(1f);
        double best = -1;
        for (Entity e : c.world.getEntities()) {
            if (!(e instanceof LivingEntity) || e == c.player || !e.isAlive()) continue;
            if (c.player.distanceTo(e) > Module.AIM.settings.range) continue;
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

        updateEsp(c);
        applyAimAssist(c);

        applyFlight(c);

        boolean maceWindow = Module.MACE.enabled && !c.player.isOnGround()
                && c.player.fallDistance >= Math.max(
                        Module.MACE.settings.breachHeight, Module.MACE.settings.densityHeight);
        if (maceWindow
                && c.crosshairTarget instanceof EntityHitResult hit
                && isTarget(hit.getEntity(), Module.MACE)
                && c.player.distanceTo(hit.getEntity()) <= Module.MACE.settings.range) {
            int maceSlot = hotbarSlot(c, Items.MACE);
            if (maceSlot >= 0 && c.player.getInventory().getSelectedSlot() != maceSlot) {
                if (maceOldSlot < 0) maceOldSlot = c.player.getInventory().getSelectedSlot();
                c.player.getInventory().setSelectedSlot(maceSlot);
            }
        }

        // The server remains authoritative: this only attacks the entity already under the crosshair.
        boolean maceAttack = maceWindow && c.player.getMainHandStack().isOf(Items.MACE);
        if ((Module.TRIGGER.enabled || Module.TRIGGER.keyActive || maceAttack)
                && c.crosshairTarget instanceof EntityHitResult hit
                && isTarget(hit.getEntity(), maceAttack ? Module.MACE : Module.TRIGGER)
                && c.player.getAttackCooldownProgress(0f) >= 1f
                && c.player.distanceTo(hit.getEntity()) <= (maceAttack
                        ? Module.MACE.settings.range : Module.TRIGGER.settings.range)) {
            long now = System.currentTimeMillis();
            int delay = maceAttack ? Module.MACE.settings.delayMs : Module.TRIGGER.settings.delayMs;
            if (now - lastAttack >= Math.max(0, delay)) {
                c.interactionManager.attackEntity(c.player, hit.getEntity());
                c.player.swingHand(Hand.MAIN_HAND);
                lastAttack = now;
                restoreMace(c);
            }
        }
        if (c.player.isOnGround()) restoreMace(c);

        long now = System.currentTimeMillis();
        tickCrystal(c, now);
        tickAnchor(c, now);
        tickMinecart(c, now);
        tickCrossbow(c, now);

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
        int slot = hotbarSlot(c, item);
        if (slot >= 0) {
            c.player.getInventory().setSelectedSlot(slot);
            return true;
        }
        message("Missing " + item.getName().getString() + " in hotbar");
        return false;
    }

    private static int hotbarSlot(MinecraftClient c, Item item) {
        for (int slot = 0; slot < 9; slot++) {
            if (c.player.getInventory().getStack(slot).isOf(item)) return slot;
        }
        return -1;
    }

    private static boolean interactBlockWithItem(MinecraftClient c, Item item, BlockHitResult hit) {
        int slot = hotbarSlot(c, item);
        if (slot < 0) {
            message("Missing " + item.getName().getString() + " in hotbar");
            return false;
        }
        int previousSlot = c.player.getInventory().getSelectedSlot();
        c.player.getInventory().setSelectedSlot(slot);
        try {
            c.interactionManager.interactBlock(c.player, Hand.MAIN_HAND, hit);
            c.player.swingHand(Hand.MAIN_HAND);
        } finally {
            c.player.getInventory().setSelectedSlot(previousSlot);
        }
        return true;
    }

    private static void tickCrystal(MinecraftClient c, long now) {
        if (!Module.CRYSTAL.enabled) {
            crystalHadTarget = false;
            return;
        }
        boolean targetNearby = hasTargetNear(c, c.player.getBoundingBox().getCenter(), Module.CRYSTAL);
        if (Module.CRYSTAL.settings.stopOnKill && crystalHadTarget && !targetNearby) {
            Module.CRYSTAL.enabled = false;
            crystalHadTarget = false;
            Config.save();
            return;
        }
        crystalHadTarget |= targetNearby;
        if (Module.CRYSTAL.settings.stopOnKill && !targetNearby) return;
        if (c.crosshairTarget instanceof EntityHitResult entityHit
                && entityHit.getEntity() instanceof EndCrystalEntity crystal
                && c.player.distanceTo(crystal) <= Module.CRYSTAL.settings.range
                && now - lastCrystalBreak >= Module.CRYSTAL.settings.breakDelayMs) {
            c.interactionManager.attackEntity(c.player, crystal);
            c.player.swingHand(Hand.MAIN_HAND);
            lastCrystalBreak = now;
            return;
        }
        if (now - lastCrystalPlace < Module.CRYSTAL.settings.placeDelayMs) return;
        if (!(c.crosshairTarget instanceof BlockHitResult blockHit)) return;
        if (!Module.CRYSTAL.settings.rightClick) return;
        var pos = blockHit.getBlockPos();
        var state = c.world.getBlockState(pos);
        if (c.player.getEyePos().squaredDistanceTo(blockHit.getPos()) > Module.CRYSTAL.settings.range * Module.CRYSTAL.settings.range
                || !hasTargetNear(c, Vec3d.ofCenter(pos), Module.CRYSTAL)) return;
        if (Module.CRYSTAL.settings.autoObsidian
                && !state.isOf(Blocks.OBSIDIAN) && !state.isOf(Blocks.BEDROCK)
                && state.isSolidBlock(c.world, pos)
                && c.world.getBlockState(pos.offset(blockHit.getSide())).isAir()) {
            if (interactBlockWithItem(c, Module.CRYSTAL.settings.obsidianItem.item(),
                    new BlockHitResult(blockHit.getPos(), blockHit.getSide(), pos, false))) lastCrystalPlace = now;
            return;
        }
        if ((!state.isOf(Blocks.OBSIDIAN) && !state.isOf(Blocks.BEDROCK))
                || !c.world.getBlockState(pos.up()).isAir()
                || !c.world.getBlockState(pos.up(2)).isAir()) return;
        if (Module.CRYSTAL.settings.stopOnKill && !hasTargetNear(c, Vec3d.ofCenter(pos), Module.CRYSTAL)) return;
        if (interactBlockWithItem(c, Items.END_CRYSTAL, blockHit)) lastCrystalPlace = now;
    }

    private static void tickAnchor(MinecraftClient c, long now) {
        if (!Module.ANCHOR.enabled || now - lastAnchor < Math.max(0, Module.ANCHOR.settings.delayMs)
                || !(c.crosshairTarget instanceof BlockHitResult hit)) return;
        if (c.world.getRegistryKey().equals(World.NETHER)) return;

        var pos = hit.getBlockPos();
        var state = c.world.getBlockState(pos);
        Vec3d center = Vec3d.ofCenter(pos);
        if (c.player.getEyePos().squaredDistanceTo(hit.getPos()) > Module.ANCHOR.settings.range * Module.ANCHOR.settings.range
                || !hasTargetNear(c, center, Module.ANCHOR)) return;
        if (Module.ANCHOR.settings.safeAnchor
                && c.player.getBoundingBox().getCenter().distanceTo(center) < 5.0) return;

        if (!state.isOf(Blocks.RESPAWN_ANCHOR)) {
            if (c.world.getBlockState(pos.offset(hit.getSide())).isAir()
                    && interactBlockWithItem(c, Items.RESPAWN_ANCHOR, hit)) lastAnchor = now;
            return;
        }

        int charges = state.get(RespawnAnchorBlock.CHARGES);
        if (charges == 0) {
            if (interactBlockWithItem(c, Items.GLOWSTONE, hit)) lastAnchor = now;
            return;
        }
        int previousSlot = c.player.getInventory().getSelectedSlot();
        int emptySlot = firstNonItemSlot(c, Items.GLOWSTONE);
        if (emptySlot < 0) return;
        c.player.getInventory().setSelectedSlot(emptySlot);
        try {
            c.interactionManager.interactBlock(c.player, Hand.MAIN_HAND, hit);
            c.player.swingHand(Hand.MAIN_HAND);
        } finally {
            c.player.getInventory().setSelectedSlot(previousSlot);
        }
        lastAnchor = now;
    }

    private static int firstNonItemSlot(MinecraftClient c, Item item) {
        for (int slot = 0; slot < 9; slot++) {
            if (!c.player.getInventory().getStack(slot).isOf(item)) return slot;
        }
        return -1;
    }

    private static void tickMinecart(MinecraftClient c, long now) {
        if (!Module.CART.enabled || !cartSequenceActive
                || now - lastCart < Math.max(0, Module.CART.settings.delayMs)) return;
        if (cartStep == 0) {
            if (!(c.crosshairTarget instanceof BlockHitResult hit)
                    || c.player.getEyePos().squaredDistanceTo(hit.getPos())
                    > Module.CART.settings.range * Module.CART.settings.range) return;
            BlockPos requestedRail = hit.getBlockPos().offset(hit.getSide());
            if (Module.CART.settings.skipRail) {
                if (!c.world.getBlockState(hit.getBlockPos()).isIn(BlockTags.RAILS)) return;
                cartRailPos = hit.getBlockPos();
                cartStep = 1;
                return;
            }
            if (!c.world.getBlockState(requestedRail).isAir()
                    || !c.world.getBlockState(hit.getBlockPos()).isSolidBlock(c.world, hit.getBlockPos())) return;
            cartRailPos = requestedRail;
            if (interactBlockWithItem(c, Items.ACTIVATOR_RAIL, hit)) {
                cartStep = 1;
                lastCart = now;
            }
            return;
        }
        if (cartRailPos == null) { cartSequenceActive = false; return; }
        var railState = c.world.getBlockState(cartRailPos);
        if (cartStep == 1) {
            if (!railState.isIn(BlockTags.RAILS)) return;
            if (Module.CART.settings.skipPower
                    || (railState.isOf(Blocks.ACTIVATOR_RAIL) && railState.get(PoweredRailBlock.POWERED))) {
                cartStep = 2;
                return;
            }
            BlockHitResult powerTarget = adjacentPowerSurface(c, cartRailPos);
            if (powerTarget != null && interactBlockWithItem(c, Items.REDSTONE_BLOCK, powerTarget)) {
                cartStep = 2;
                lastCart = now;
            }
            return;
        }
        if (cartStep == 2) {
            if (!railState.isIn(BlockTags.RAILS)) return;
            if (!Module.CART.settings.skipPower
                    && (!railState.isOf(Blocks.ACTIVATOR_RAIL) || !railState.get(PoweredRailBlock.POWERED))) return;
            if (Module.CART.settings.skipMinecart) {
                cartSequenceActive = false;
                cartStep = 0;
                cartRailPos = null;
                return;
            }
            if (c.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(cartRailPos))
                    > Module.CART.settings.range * Module.CART.settings.range
                    || !hasTargetNear(c, Vec3d.ofCenter(cartRailPos), Module.CART)) return;
            BlockHitResult railHit = new BlockHitResult(Vec3d.ofCenter(cartRailPos), Direction.UP, cartRailPos, false);
            if (interactBlockWithItem(c, Items.TNT_MINECART, railHit)) {
                lastCart = now;
                cartSequenceActive = false;
                cartStep = 0;
                cartRailPos = null;
            }
        }
    }

    private static BlockHitResult adjacentPowerSurface(MinecraftClient c, BlockPos railPos) {
        for (Direction direction : new Direction[] {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
            BlockPos support = railPos.offset(direction).down();
            if (!c.world.getBlockState(support).isSolidBlock(c.world, support)
                    || !c.world.getBlockState(support.up()).isAir()) continue;
            return new BlockHitResult(Vec3d.ofCenter(support).add(0, 0.5, 0),
                    Direction.UP, support, false);
        }
        return null;
    }

    private static void tickCrossbow(MinecraftClient c, long now) {
        if (!Module.XBOW.enabled || !xbowSequenceActive) {
            if (xbowChargeStarted > 0 && c.player.isUsingItem()
                    && c.player.getActiveItem().isOf(Items.CROSSBOW)) {
                c.options.useKey.setPressed(previousUsePressed);
                c.player.stopUsingItem();
            }
            if (xbowOldSlot >= 0 && xbowOldSlot < 9) {
                c.player.getInventory().setSelectedSlot(xbowOldSlot);
                xbowOldSlot = -1;
            }
            xbowSequenceActive = false;
            xbowChargeStarted = 0;
            return;
        }
        int slot = hotbarSlot(c, Items.CROSSBOW);
        if (slot < 0) {
            if (now - lastXbow >= Math.max(500, Module.XBOW.settings.delayMs)) {
                message("Missing crossbow in hotbar");
                lastXbow = now;
            }
            return;
        }
        if (c.player.getInventory().getSelectedSlot() != slot) {
            if (xbowOldSlot < 0) xbowOldSlot = c.player.getInventory().getSelectedSlot();
            c.player.getInventory().setSelectedSlot(slot);
            return;
        }
        if (now - lastXbow < Math.max(0, Module.XBOW.settings.delayMs)) return;

        ItemStack stack = c.player.getMainHandStack();
        if (CrossbowItem.isCharged(stack)) {
            if (!Module.XBOW.settings.skipFire
                    && (!(c.crosshairTarget instanceof EntityHitResult hit)
                    || !isTarget(hit.getEntity(), Module.XBOW)
                    || c.player.distanceTo(hit.getEntity()) > Module.XBOW.settings.range)) return;
            if (Module.XBOW.settings.skipFire) {
                restoreXbow(c);
                xbowSequenceActive = false;
                return;
            }
            c.interactionManager.interactItem(c.player, Hand.MAIN_HAND);
            c.player.swingHand(Hand.MAIN_HAND);
            lastXbow = now;
            restoreXbow(c);
            xbowSequenceActive = false;
            return;
        }
        if (Module.XBOW.settings.skipCharge) {
            restoreXbow(c);
            xbowSequenceActive = false;
            return;
        }
        if (c.player.isUsingItem() && c.player.getActiveItem().isOf(Items.CROSSBOW)) {
            if (now - xbowChargeStarted >= Math.max(1250, Module.XBOW.settings.delayMs)) {
                c.options.useKey.setPressed(previousUsePressed);
                c.player.stopUsingItem();
                xbowChargeStarted = 0;
                lastXbow = now;
            }
            return;
        }
        if (c.player.isUsingItem()) return;
        if (xbowChargeStarted > 0) {
            if (now - xbowChargeStarted >= Math.max(1500, Module.XBOW.settings.delayMs + 250)) {
                message("Crossbow charge did not start");
                xbowChargeStarted = 0;
                xbowSequenceActive = false;
                restoreXbow(c);
            }
            return;
        }
        previousUsePressed = c.options.useKey.isPressed();
        c.options.useKey.setPressed(true);
        c.interactionManager.interactItem(c.player, Hand.MAIN_HAND);
        xbowChargeStarted = now;
    }

    private static void restoreMace(MinecraftClient c) {
        if (maceOldSlot >= 0 && maceOldSlot < 9) {
            c.player.getInventory().setSelectedSlot(maceOldSlot);
        }
        maceOldSlot = -1;
    }

    private static void restoreXbow(MinecraftClient c) {
        if (xbowOldSlot >= 0 && xbowOldSlot < 9) {
            c.player.getInventory().setSelectedSlot(xbowOldSlot);
        }
        xbowOldSlot = -1;
    }

    private static boolean isTarget(Entity entity, Module module) {
        if (!(entity instanceof LivingEntity living) || !living.isAlive()) return false;
        boolean player = living instanceof PlayerEntity;
        if (player && ((PlayerEntity) living).isSpectator()) return false;
        return switch (module.settings.targetMode) {
            case PLAYERS -> player;
            case MOBS -> !player;
            case BOTH -> true;
        };
    }

    private static boolean hasTargetNear(MinecraftClient c, Vec3d position, Module module) {
        double rangeSquared = module.settings.range * module.settings.range;
        for (Entity entity : c.world.getEntities()) {
            if (entity != c.player && isTarget(entity, module)
                    && entity.getBoundingBox().getCenter().squaredDistanceTo(position) <= rangeSquared) return true;
        }
        return false;
    }

    private static void applyFlight(MinecraftClient c) {
        if (!Module.FLIGHT.enabled) return;
        if (c.player.getAbilities().allowFlying) {
            c.player.getAbilities().setFlySpeed((float) (Module.FLIGHT.settings.flightSpeed / 10.0));
            return;
        }
        if (!c.isInSingleplayer()) return;
        double forward = (c.options.forwardKey.isPressed() ? 1 : 0)
                - (c.options.backKey.isPressed() ? 1 : 0);
        double sideways = (c.options.leftKey.isPressed() ? 1 : 0)
                - (c.options.rightKey.isPressed() ? 1 : 0);
        double yaw = Math.toRadians(c.player.getYaw());
        double speed = Module.FLIGHT.settings.flightSpeed;
        double x = (-Math.sin(yaw) * forward + Math.cos(yaw) * sideways) * speed;
        double z = (Math.cos(yaw) * forward + Math.sin(yaw) * sideways) * speed;
        double y = (c.options.jumpKey.isPressed() ? speed : 0)
                - (c.options.sneakKey.isPressed() ? speed : 0);
        c.player.setVelocity(x, y, z);
        c.player.fallDistance = 0;
    }

    private static void applyAimAssist(MinecraftClient c) {
        if (!Module.AIM.enabled || (!c.options.attackKey.isPressed() && !Module.AIM.keyActive)) return;
        Vec3d eye = c.player.getEyePos();
        Vec3d look = c.player.getRotationVec(1f);
        LivingEntity best = null;
        double bestAngle = Module.AIM.settings.fov / 2.0;
        for (Entity entity : c.world.getEntities()) {
            if (!isTarget(entity, Module.AIM) || c.player.distanceTo(entity) > Module.AIM.settings.range
                    || !c.player.canSee(entity)) continue;
            LivingEntity candidate = (LivingEntity) entity;
            Vec3d delta = candidate.getEyePos().subtract(eye);
            if (delta.lengthSquared() < 0.0001) continue;
            double angle = Math.toDegrees(Math.acos(MathHelper.clamp(look.dotProduct(delta.normalize()), -1.0, 1.0)));
            if (angle < bestAngle) {
                best = candidate;
                bestAngle = angle;
            }
        }
        if (best == null) return;
        Vec3d delta = best.getEyePos().subtract(eye);
        float targetYaw = (float) (Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0);
        float targetPitch = (float) -Math.toDegrees(Math.atan2(delta.y, Math.sqrt(delta.x * delta.x + delta.z * delta.z)));
        float strength = (float) (Module.AIM.settings.strength * Module.AIM.settings.smoothing);
        c.player.setYaw(c.player.getYaw() + MathHelper.wrapDegrees(targetYaw - c.player.getYaw()) * strength);
        c.player.setPitch(MathHelper.clamp(
                c.player.getPitch() + (targetPitch - c.player.getPitch()) * strength, -90.0f, 90.0f));
    }

    private static void updateEsp(MinecraftClient c) {
        if (glowWorld != c.world) {
            clearGlow();
            glowWorld = c.world;
        }
        if (Module.ESP.enabled) {
            for (PlayerEntity player : c.world.getPlayers()) {
                if (player == c.player || c.player.distanceTo(player) > Module.ESP.settings.range) continue;
                previousGlow.putIfAbsent(player, player.isGlowing());
                player.setGlowing(true);
            }
            Iterator<Map.Entry<PlayerEntity, Boolean>> iterator = previousGlow.entrySet().iterator();
            while (iterator.hasNext()) {
                Map.Entry<PlayerEntity, Boolean> entry = iterator.next();
                if (c.world.getPlayers().contains(entry.getKey())
                        && c.player.distanceTo(entry.getKey()) <= Module.ESP.settings.range) continue;
                entry.getKey().setGlowing(entry.getValue());
                iterator.remove();
            }
        } else {
            clearGlow();
        }
    }

    private static void clearGlow() {
        previousGlow.forEach((player, glowing) -> player.setGlowing(glowing));
        previousGlow.clear();
    }

    private static void restore(MinecraftClient c) {
        if (oldSlot >= 0 && oldSlot < 9) c.player.getInventory().setSelectedSlot(oldSlot);
        oldSlot = -1;
    }

    static void action(MinecraftClient c, Module m) {
        if (c.player == null || c.world == null || c.interactionManager == null || c.currentScreen != null) return;
        if (pearlTicks >= 0) return;
        long now = System.currentTimeMillis();
        if (m == Module.CART) {
            if (!(c.crosshairTarget instanceof BlockHitResult)) return;
            cartSequenceActive = true;
            cartStep = 0;
            cartRailPos = null;
            lastCart = 0;
            return;
        }
        if (m == Module.XBOW) {
            xbowSequenceActive = true;
            lastXbow = 0;
            return;
        }
        if (m == Module.COBWEB) {
            if (now - lastAction < Math.max(0, m.settings.delayMs)) return;
            if (!(c.crosshairTarget instanceof BlockHitResult hit)) return;
            if (c.player.getEyePos().squaredDistanceTo(hit.getPos()) > 4.5 * 4.5) return;
            oldSlot = c.player.getInventory().getSelectedSlot();
            if (!select(c, Items.COBWEB)) { oldSlot = -1; return; }
            try {
                c.interactionManager.interactBlock(c.player, Hand.MAIN_HAND, hit);
                c.player.swingHand(Hand.MAIN_HAND);
            } finally {
                restore(c);
            }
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
            pearlTicks = Math.max(0, Math.min(5, m.settings.pearlDelayTicks));
        }
    }
}
