package com.latexoutbreak.client;

import com.latexoutbreak.client.model.AnthroBeastModel;
import com.latexoutbreak.client.model.BeastModels;
import com.latexoutbreak.infection.Strain;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;

import java.util.EnumMap;
import java.util.Map;

/**
 * Draws a transformed player as their full beast body. The normal player model is hidden by
 * PlayerEntityRendererMixin; this copies its pose (walking, swinging, sneaking, swimming) onto the beast rig.
 */
public class LatexPlayerFeature extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
    private static final Map<Strain, AnthroBeastModel<AbstractClientPlayerEntity>> MODELS = new EnumMap<>(Strain.class);

    public LatexPlayerFeature(FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> context) {
        super(context);
    }

    public static AnthroBeastModel<AbstractClientPlayerEntity> modelFor(Strain strain) {
        return MODELS.computeIfAbsent(strain, s -> new AnthroBeastModel<>(BeastModels.create(s).createModel(), s));
    }

    /** The strain to draw this player as, or null if they look human. */
    public static Strain beastStrain(AbstractClientPlayerEntity player) {
        ClientInfectionState.Entry entry = ClientInfectionState.get(player.getId());
        if (entry == null || !entry.transformed() || entry.strain() == Strain.NONE) return null;
        return entry.strain();
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, AbstractClientPlayerEntity player,
                       float limbAngle, float limbDistance, float tickDelta, float animationProgress, float headYaw, float headPitch) {
        Strain strain = beastStrain(player);
        if (strain == null || player.isInvisible()) return;

        AnthroBeastModel<AbstractClientPlayerEntity> model = modelFor(strain);
        PlayerEntityModel<AbstractClientPlayerEntity> human = getContextModel();
        human.copyBipedStateTo(model);
        model.handSwingProgress = human.handSwingProgress;
        model.riding = human.riding;
        model.child = false;
        model.animateModel(player, limbAngle, limbDistance, tickDelta);
        model.setAngles(player, limbAngle, limbDistance, animationProgress, headYaw, headPitch);

        int overlay = LivingEntityRenderer.getOverlay(player, 0.0f);
        model.render(matrices, vertexConsumers.getBuffer(RenderLayer.getEntityCutoutNoCull(AnthroBeastRenderer.texture(strain))), light, overlay);
        model.render(matrices, vertexConsumers.getBuffer(RenderLayer.getEyes(AnthroBeastRenderer.eyes(strain))),
                LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV);
    }
}
