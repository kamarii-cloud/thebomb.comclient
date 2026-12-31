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

    @Override
    public void onInitializeClient() {
        Config.load();
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("thebombclient", "main"));
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.thebombclient.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        HudElementRegistry.addLast(Identifier.of("thebombclient", "hud"), Hud::render);
    }

    private void tick(MinecraftClient client) {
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
            if (!pressed || client.currentScreen != null) continue;
            if (m.isAction()) {
                if (m.enabled) Practice.action(client, m);
            } else {
                toggle(client, m);
            }
        }
        Practice.tick(client);
    }

    static void toggle(MinecraftClient client, Module m) {
        m.enabled = !m.enabled;
        if (m == Module.FLIGHT && client.player != null) {
            var abilities = client.player.getAbilities();
            if (abilities.allowFlying) {
                abilities.flying = m.enabled || client.player.isSpectator();
                client.player.sendAbilitiesUpdate();
            } else if (m.enabled) {
                Practice.message("Flight not permitted here");
            }
        }
        Config.save();
    }
}
