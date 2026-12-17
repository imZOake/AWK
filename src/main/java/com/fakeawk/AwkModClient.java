package com.fakeawk;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/** Regista a tecla G e abre a animacao do Awk quando carregas nela. */
public class AwkModClient implements ClientModInitializer {
	public static KeyBinding PLAY_KEY;

	@Override
	public void onInitializeClient() {
		PLAY_KEY = KeyBindingHelper.registerKeyBinding(new KeyBinding(
				"key.fakeawk.play", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, "category.fakeawk"));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (PLAY_KEY.wasPressed()) {
				// so abre no jogo (sem outro menu aberto)
				if (client.player != null && client.currentScreen == null) {
					client.setScreen(new AwkScreen());
				}
			}
		});
	}
}
