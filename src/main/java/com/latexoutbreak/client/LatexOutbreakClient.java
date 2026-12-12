package com.latexoutbreak.client;

import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.common.NeoForge;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.block.ModBlocks;
import com.latexoutbreak.entity.ModEntities;
import com.latexoutbreak.network.InfectionSyncPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;

import net.minecraft.network.chat.Component;
import com.latexoutbreak.infection.Infection;
import com.latexoutbreak.infection.Strain;

@Mod(value = LatexOutbreak.MOD_ID, dist = Dist.CLIENT)
public class LatexOutbreakClient {
    public LatexOutbreakClient(IEventBus modBus) {
        modBus.addListener(LatexOutbreakClient::registerRenderers);
        modBus.addListener(LatexOutbreakClient::addPlayerLayers);
        modBus.addListener((RegisterGuiLayersEvent e) ->
                e.registerAboveAll(LatexOutbreak.id("infection_hud"), (graphics, deltaTracker) -> drawHud(graphics)));

        LatexOutbreak.clientSyncHandler = ClientInfectionState::accept;
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> ClientInfectionState.clear());
        SoundClient.init(modBus);
        com.latexoutbreak.client.anim.AnimClient.init(modBus);
        com.latexoutbreak.client.lab.LabClient.init(modBus);
        com.latexoutbreak.client.facility.FacilityClient.init(modBus);
        com.latexoutbreak.client.security.SecurityClient.init(modBus);
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.DARK_GOO_WOLF.get(), ctx -> new AnthroBeastRenderer<>(ctx, Strain.DARK, 1.0f));
        event.registerEntityRenderer(ModEntities.WHITE_GOO_CAT.get(), ctx -> new AnthroBeastRenderer<>(ctx, Strain.WHITE, 1.0f));
        event.registerEntityRenderer(ModEntities.GOO_SHARK.get(), ctx -> new AnthroBeastRenderer<>(ctx, Strain.SHARK, 1.0f));
        event.registerEntityRenderer(ModEntities.GOO_FOX.get(), ctx -> new AnthroBeastRenderer<>(ctx, Strain.FOX, 0.95f));
        event.registerEntityRenderer(ModEntities.GOO_TIGER.get(), ctx -> new AnthroBeastRenderer<>(ctx, Strain.TIGER, 1.12f));
        event.registerEntityRenderer(ModEntities.GOO_DRAGON.get(), ctx -> new AnthroBeastRenderer<>(ctx, Strain.DRAGON, 1.0f));
        event.registerEntityRenderer(ModEntities.GOO_BAT.get(), ctx -> new AnthroBeastRenderer<>(ctx, Strain.BAT, 0.5f));
        event.registerEntityRenderer(ModEntities.GOO_SNAKE.get(), ctx -> new AnthroBeastRenderer<>(ctx, Strain.SNAKE, 1.0f));
        event.registerEntityRenderer(ModEntities.GOO_SQUID.get(), ctx -> new AnthroBeastRenderer<>(ctx, Strain.SQUID, 1.0f));
        event.registerEntityRenderer(ModEntities.GOO_DEER.get(), ctx -> new AnthroBeastRenderer<>(ctx, Strain.DEER, 1.0f));
        event.registerEntityRenderer(ModEntities.LUMEN_OTTER.get(), ctx -> new AnthroBeastRenderer<>(ctx,
                com.latexoutbreak.client.model.BeastModels.otter(), Strain.NONE, "lumen_otter", 0.55f));
        event.registerEntityRenderer(ModEntities.GOO_SPIT.get(), ThrownItemRenderer::new);
    }

    /** Every player renderer (wide and slim arms) gets the beast-body layer. */
    private static void addPlayerLayers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) {
                renderer.addLayer(new LatexPlayerFeature(renderer));
            }
        }
    }

    /** Infection meter in the top-left corner. */
    private static void drawHud(GuiGraphics ctx) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.options.hideGui) return;
        ClientInfectionState.Entry entry = ClientInfectionState.get(client.player.getId());
        if (entry == null) return;

        int x = 6, y = 6;
        Integer rgb = entry.strain().color().getColor();
        int color = 0xFF000000 | (rgb == null ? 0xFFFFFF : rgb);
        if (entry.transformed()) {
            ctx.drawString(client.font,
                    Component.translatable("hud.latexoutbreak.form", Infection.formName(entry.strain(), entry.hybrid())), x, y, color);
            return;
        }
        ctx.drawString(client.font, Component.translatable("hud.latexoutbreak.infection", entry.progress()), x, y, 0xFFFFFFFF);
        int width = 100;
        ctx.fill(x, y + 11, x + width + 2, y + 17, 0xAA000000);
        ctx.fill(x + 1, y + 12, x + 1 + entry.progress() * width / 100, y + 16, color);
    }
}
