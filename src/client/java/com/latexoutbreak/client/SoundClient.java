package com.latexoutbreak.client;

import com.latexoutbreak.ModSounds;
import com.latexoutbreak.infection.Infection;
import com.latexoutbreak.network.CallPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/** Client-side sound features: the infection heartbeat and the beast call key. */
public final class SoundClient {
    private static final KeyBinding CALL = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.latexoutbreak.call", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_V, "category.latexoutbreak"));

    private static int heartbeatTimer;

    static void init() {
        Infection.clientLookup = player -> {
            ClientInfectionState.Entry e = ClientInfectionState.get(player.getId());
            return e != null && e.transformed() ? e.strain() : null;
        };
        ClientTickEvents.END_CLIENT_TICK.register(SoundClient::tick);
    }

    private static void tick(MinecraftClient client) {
        if (client.player == null || client.world == null) return;
        ClientInfectionState.Entry entry = ClientInfectionState.get(client.player.getId());

        while (CALL.wasPressed()) {
            if (entry != null && entry.transformed()) ClientPlayNetworking.send(CallPayload.INSTANCE);
        }

        // A heartbeat that only the infected player hears, quickening as the goo takes over.
        if (client.isPaused() || entry == null || entry.transformed() || entry.progress() < 25) {
            heartbeatTimer = 0;
            return;
        }
        if (--heartbeatTimer <= 0) {
            float p = (entry.progress() - 25) / 75f;
            heartbeatTimer = Math.round(40 - 26 * p);
            client.getSoundManager().play(PositionedSoundInstance.master(ModSounds.HEARTBEAT, 1f, 0.35f + 0.45f * p));
        }
    }

    private SoundClient() { }
}
