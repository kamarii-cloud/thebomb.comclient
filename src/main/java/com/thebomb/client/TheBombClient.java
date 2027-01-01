package com.thebomb.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import java.util.EnumSet;

public class TheBombClient implements ClientModInitializer {
    private static final EnumSet<Module> held = EnumSet.noneOf(Module.class);
    private static KeyBinding menuKey;
    private static float previousFlySpeed = -1;
    private static int appliedMenuKey = Integer.MIN_VALUE;

    @Override
    public void onInitializeClient() {
        Config.load();
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("thebombclient", "main"));
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.thebombclient.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));
        applyMenuKey();
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        HudElementRegistry.addLast(Identifier.of("thebombclient", "hud"), Hud::render);
    }

    private void tick(MinecraftClient client) {
        applyMenuKey();
        while (menuKey.wasPressed()) {
            if (client.currentScreen == null) client.setScreen(new MenuScreen());
        }
        if (client.player == null || client.world == null) {
            Practice.reset();
            return;
        }
        for (Module m : Module.values()) {
            boolean down = m.key >= 0 && InputUtil.isKeyPressed(client.getWindow(), m.key);
            boolean pressed = down && held.add(m);
            if (!down) held.remove(m);
            m.keyActive = down;
            if (!pressed || client.currentScreen != null) continue;
            if (m == Module.TRIGGER) continue;
            if (m.isAction()) {
                if (m.enabled) Practice.action(client, m);
            } else {
                toggle(client, m);
            }
        }
        Practice.tick(client);
    }

    private static void applyMenuKey() {
        if (appliedMenuKey == Config.guiKey) return;
        var bound = Config.guiKey < 0 ? InputUtil.UNKNOWN_KEY
                : InputUtil.Type.KEYSYM.createFromCode(Config.guiKey);
        menuKey.setBoundKey(bound);
        KeyBinding.updateKeysByCode();
        appliedMenuKey = Config.guiKey;
    }

    static void toggle(MinecraftClient client, Module m) {
        m.enabled = !m.enabled;
        if (m == Module.FLIGHT && client.player != null) {
            var abilities = client.player.getAbilities();
            if (abilities.allowFlying) {
                if (m.enabled) {
                    if (previousFlySpeed < 0) previousFlySpeed = abilities.getFlySpeed();
                    abilities.flying = true;
                    abilities.setFlySpeed((float) (Module.FLIGHT.settings.flightSpeed / 10.0));
                } else {
                    abilities.flying = client.player.isSpectator();
                    if (previousFlySpeed >= 0) abilities.setFlySpeed(previousFlySpeed);
                    previousFlySpeed = -1;
                }
                client.player.sendAbilitiesUpdate();
            } else if (m.enabled) {
                Practice.message(client.isInSingleplayer()
                        ? "Flight assist: WASD, jump up, sneak down"
                        : "Survival flight requires server permission");
            }
        }
        Config.save();
    }
}
