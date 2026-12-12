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
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.text.Text;

public class LatexOutbreakClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.<ZombieEntity>register(ModEntities.DARK_GOO_WOLF, ctx -> new LatexBeastRenderer(ctx,
                LatexOutbreak.id("textures/entity/dark_goo_wolf.png"), LatexOutbreak.id("textures/entity/dark_goo_wolf_eyes.png")));
        EntityRendererRegistry.<ZombieEntity>register(ModEntities.WHITE_GOO_CAT, ctx -> new LatexBeastRenderer(ctx,
                LatexOutbreak.id("textures/entity/white_goo_cat.png"), LatexOutbreak.id("textures/entity/white_goo_cat_eyes.png")));
        EntityRendererRegistry.register(ModEntities.GOO_SHARK, GooSharkRenderer::new);

        BlockRenderLayerMap.INSTANCE.putBlocks(RenderLayer.getTranslucent(), ModBlocks.DARK_GOO_PUDDLE, ModBlocks.WHITE_GOO_PUDDLE);

        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof PlayerEntityRenderer playerRenderer) {
                helper.register(new LatexPlayerFeature(playerRenderer));
            }
        });

        ClientPlayNetworking.registerGlobalReceiver(InfectionSyncPayload.ID, (payload, context) -> ClientInfectionState.accept(payload));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientInfectionState.clear());

        HudRenderCallback.EVENT.register((ctx, tickCounter) -> drawHud(ctx));
    }

    /** Infection meter in the top-left corner. */
    private static void drawHud(DrawContext ctx) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.options.hudHidden) return;
        ClientInfectionState.Entry entry = ClientInfectionState.get(client.player.getId());
        if (entry == null) return;

        int x = 6, y = 6;
        int color = switch (entry.strain()) {
            case WHITE -> 0xFFE8E8F0;
            case SHARK -> 0xFF5FA8D3;
            default -> 0xFF7A4FE0;
        };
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
