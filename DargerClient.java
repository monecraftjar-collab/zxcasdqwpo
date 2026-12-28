package com.darger.client;

import com.darger.Net;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class DargerClient implements ClientModInitializer {
    static Net.State state;

    @Override
    public void onInitializeClient() {
        KeyBinding cycle = key("cycle", GLFW.GLFW_KEY_Z);
        KeyBinding use = key("use", GLFW.GLFW_KEY_X);
        KeyBinding quests = key("quests", GLFW.GLFW_KEY_KP_0);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (cycle.wasPressed()) send(Net.CYCLE);
            while (use.wasPressed()) send(Net.USE);
            while (quests.wasPressed()) send(Net.OPEN);
        });

        ClientPlayNetworking.registerGlobalReceiver(Net.State.ID, (payload, context) -> {
            state = payload;
            if (payload.open()) context.client().setScreen(new QuestScreen());
        });
    }

    static void send(int type) {
        if (ClientPlayNetworking.canSend(Net.Action.ID)) ClientPlayNetworking.send(new Net.Action(type));
    }

    private static KeyBinding key(String name, int code) {
        return KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.darger." + name, InputUtil.Type.KEYSYM, code, "category.darger"));
    }
}
