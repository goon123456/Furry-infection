package com.latexoutbreak.client;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.block.ModBlocks;
import com.latexoutbreak.entity.ModEntities;
import com.latexoutbreak.network.InfectionSyncPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.FlyingItemEntityRenderer;
import com.latexoutbreak.infection.Strain;
import net.minecraft.text.Text;

public class LatexOutbreakClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(ModEntities.DARK_GOO_WOLF, ctx -> new AnthroBeastRenderer<>(ctx, Strain.DARK, 1.0f));
        EntityRendererRegistry.register(ModEntities.WHITE_GOO_CAT, ctx -> new AnthroBeastRenderer<>(ctx, Strain.WHITE, 1.0f));
        EntityRendererRegistry.register(ModEntities.GOO_SHARK, ctx -> new AnthroBeastRenderer<>(ctx, Strain.SHARK, 1.0f));
        EntityRendererRegistry.register(ModEntities.GOO_FOX, ctx -> new AnthroBeastRenderer<>(ctx, Strain.FOX, 0.95f));
        EntityRendererRegistry.register(ModEntities.GOO_TIGER, ctx -> new AnthroBeastRenderer<>(ctx, Strain.TIGER, 1.12f));
        EntityRendererRegistry.register(ModEntities.GOO_DRAGON, ctx -> new AnthroBeastRenderer<>(ctx, Strain.DRAGON, 1.0f));
        EntityRendererRegistry.register(ModEntities.GOO_BAT, ctx -> new AnthroBeastRenderer<>(ctx, Strain.BAT, 0.5f));
        EntityRendererRegistry.register(ModEntities.GOO_SNAKE, ctx -> new AnthroBeastRenderer<>(ctx, Strain.SNAKE, 1.0f));
        EntityRendererRegistry.register(ModEntities.GOO_SQUID, ctx -> new AnthroBeastRenderer<>(ctx, Strain.SQUID, 1.0f));
        EntityRendererRegistry.register(ModEntities.GOO_DEER, ctx -> new AnthroBeastRenderer<>(ctx, Strain.DEER, 1.0f));
        EntityRendererRegistry.register(ModEntities.GOO_SPIT, FlyingItemEntityRenderer::new);

        BlockRenderLayerMap.INSTANCE.putBlocks(RenderLayer.getTranslucent(), ModBlocks.DARK_GOO_PUDDLE, ModBlocks.WHITE_GOO_PUDDLE);

        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof PlayerEntityRenderer playerRenderer) {
                helper.register(new LatexPlayerFeature(playerRenderer));
            }
        });

        ClientPlayNetworking.registerGlobalReceiver(InfectionSyncPayload.ID, (payload, context) -> ClientInfectionState.accept(payload));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientInfectionState.clear());

        SoundClient.init();
        HudRenderCallback.EVENT.register((ctx, tickCounter) -> drawHud(ctx));
    }

    /** Infection meter in the top-left corner. */
    private static void drawHud(DrawContext ctx) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.options.hudHidden) return;
        ClientInfectionState.Entry entry = ClientInfectionState.get(client.player.getId());
        if (entry == null) return;

        int x = 6, y = 6;
        Integer rgb = entry.strain().color().getColorValue();
        int color = 0xFF000000 | (rgb == null ? 0xFFFFFF : rgb);
        if (entry.transformed()) {
            ctx.drawTextWithShadow(client.textRenderer,
                    Text.translatable("hud.latexoutbreak.form", Text.translatable("strain.latexoutbreak." + entry.strain().id())), x, y, color);
            return;
        }
        ctx.drawTextWithShadow(client.textRenderer, Text.translatable("hud.latexoutbreak.infection", entry.progress()), x, y, 0xFFFFFFFF);
        int width = 100;
        ctx.fill(x, y + 11, x + width + 2, y + 17, 0xAA000000);
        ctx.fill(x + 1, y + 12, x + 1 + entry.progress() * width / 100, y + 16, color);
    }
}
