package com.phonebrowser;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class PhoneBrowserMod implements ClientModInitializer {

    private static KeyBinding openPhoneKey;

    @Override
    public void onInitializeClient() {
        openPhoneKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.phonebrowser.open",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_P,
                KeyBinding.Category.MISC
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openPhoneKey.wasPressed()) {
                if (client.currentScreen == null) {
                    client.setScreen(new PhoneScreen());
                } else if (client.currentScreen instanceof PhoneScreen) {
                    client.setScreen(null);
                }
            }
        });

        // Start the embedded Chromium in the background so the first phone open is fast.
        PhoneBrowser.preloadAsync();
    }

    static MinecraftClient mc() {
        return MinecraftClient.getInstance();
    }
}
