package com.latexoutbreak.client;

import com.latexoutbreak.ModSounds;
import com.latexoutbreak.infection.Infection;
import com.latexoutbreak.network.CallPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import org.lwjgl.glfw.GLFW;

/** Client-side sound features: the infection heartbeat and the beast call key. */
public final class SoundClient {
    private static final KeyMapping CALL = new KeyMapping(
            "key.latexoutbreak.call", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "category.latexoutbreak");

    private static int heartbeatTimer;

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(CALL));
        Infection.clientLookup = player -> {
            ClientInfectionState.Entry e = ClientInfectionState.get(player.getId());
            return e != null && e.transformed() ? e.strain() : null;
        };
        Infection.clientHybridLookup = player -> {
            ClientInfectionState.Entry e = ClientInfectionState.get(player.getId());
            return e != null && e.transformed() && e.isHybrid() ? e.hybrid() : com.latexoutbreak.infection.Strain.NONE;
        };
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> tick(Minecraft.getInstance()));
    }

    private static void tick(Minecraft client) {
        if (client.player == null || client.level == null) return;
        ClientInfectionState.Entry entry = ClientInfectionState.get(client.player.getId());

        while (CALL.consumeClick()) {
            if (entry != null && entry.transformed()) PacketDistributor.sendToServer(CallPayload.INSTANCE);
        }

        // A heartbeat that only the infected player hears, quickening as the goo takes over.
        if (client.isPaused() || entry == null || entry.transformed() || entry.progress() < 25) {
            heartbeatTimer = 0;
            return;
        }
        if (--heartbeatTimer <= 0) {
            float p = (entry.progress() - 25) / 75f;
            heartbeatTimer = Math.round(40 - 26 * p);
            client.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.HEARTBEAT.get(), 1f, 0.35f + 0.45f * p));
        }
    }

    private SoundClient() { }
}
