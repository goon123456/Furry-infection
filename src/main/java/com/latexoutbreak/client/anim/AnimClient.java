package com.latexoutbreak.client.anim;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.anim.BeastAction;
import com.latexoutbreak.infection.Infection;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

/** Client wiring for animations: the action packets, the emote key and the little particle extras. */
public final class AnimClient {
    public static final KeyMapping EMOTE = new KeyMapping(
            "key.latexoutbreak.emote", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, "category.latexoutbreak");

    public static void init(IEventBus modBus) {
        LatexOutbreak.clientActionHandler = ClientBeastActions::accept;
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(EMOTE));
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> ClientBeastActions.clear());
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> tick(Minecraft.getInstance()));
    }

    private static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) return;
        while (EMOTE.consumeClick()) {
            if (mc.screen == null && Infection.beastStrain(mc.player) != null) mc.setScreen(new EmoteScreen());
        }
        if (mc.isPaused()) return;
        // Shaking off: goo droplets fly from the body.
        for (Entity e : mc.level.entitiesForRendering()) {
            float p = ClientBeastActions.progress(e, BeastAction.SHAKE, 0);
            if (p < 0 || p > 0.8f) continue;
            for (int i = 0; i < 3; i++) {
                double a = e.getRandom().nextDouble() * Math.PI * 2;
                mc.level.addParticle(ParticleTypes.SPLASH, e.getX() + Math.cos(a) * 0.4, e.getY(0.4 + e.getRandom().nextDouble() * 0.5),
                        e.getZ() + Math.sin(a) * 0.4, Math.cos(a) * 0.2, 0.1, Math.sin(a) * 0.2);
            }
        }
    }

    private AnimClient() { }
}
