package com.latexoutbreak.client;

import com.latexoutbreak.client.model.AnthroBeastModel;
import com.latexoutbreak.client.model.BeastModels;
import com.latexoutbreak.infection.Strain;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import net.minecraft.client.model.geom.ModelPart;
import java.util.Map;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * Draws a transformed player as their full beast body. The normal player model is hidden by
 * PlayerEntityRendererMixin; this copies its pose (walking, swinging, sneaking, swimming) onto the beast rig.
 */
public class LatexPlayerFeature extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final Map<Strain, AnthroBeastModel<AbstractClientPlayer>> MODELS = new EnumMap<>(Strain.class);

    public LatexPlayerFeature(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> context) {
        super(context);
    }

    public static AnthroBeastModel<AbstractClientPlayer> modelFor(Strain strain) {
        return MODELS.computeIfAbsent(strain, s -> new AnthroBeastModel<>(BeastModels.create(s).bakeRoot(), s));
    }

    /** The strain to draw this player as, or null if they look human. */
    public static Strain beastStrain(AbstractClientPlayer player) {
        ClientInfectionState.Entry entry = ClientInfectionState.get(player.getId());
        if (entry == null || !entry.transformed() || entry.strain() == Strain.NONE) return null;
        return entry.strain();
    }

    @Override
    public void render(PoseStack matrices, MultiBufferSource vertexConsumers, int light, AbstractClientPlayer player,
                       float limbAngle, float limbDistance, float tickDelta, float animationProgress, float headYaw, float headPitch) {
        Strain strain = beastStrain(player);
        if (strain == null || player.isInvisible()) return;

        AnthroBeastModel<AbstractClientPlayer> model = pose(strain, player, limbAngle, limbDistance, tickDelta, animationProgress, headYaw, headPitch);
        int overlay = LivingEntityRenderer.getOverlayCoords(player, 0.0f);
        Strain hybrid = hybridStrain(player);
        if (hybrid == null) {
            draw(model, strain, matrices, vertexConsumers, light, overlay);
            return;
        }

        // A hybrid: the dominant strain's head, body and limbs wearing the second strain's ears, horns, fins,
        // wings and tail, each in its own colors. A legless form keeps its serpent tail or tentacles either way.
        AnthroBeastModel<AbstractClientPlayer> second = pose(hybrid, player, limbAngle, limbDistance, tickDelta, animationProgress, headYaw, headPitch);
        boolean swapTail = !model.legless() && !second.legless();
        List<ModelPart> hiddenInFirst = new ArrayList<>(model.features());
        if (swapTail) hiddenInFirst.addAll(model.lowerBody());
        for (ModelPart p : hiddenInFirst) p.visible = false;
        draw(model, strain, matrices, vertexConsumers, light, overlay);
        for (ModelPart p : hiddenInFirst) p.visible = true;

        List<ModelPart> skipped = second.core();
        List<ModelPart> hiddenInSecond = new ArrayList<>();
        if (second.head.hasChild("snout")) hiddenInSecond.add(second.head.getChild("snout"));
        hiddenInSecond.add(second.rightLeg);
        hiddenInSecond.add(second.leftLeg);
        if (!swapTail) hiddenInSecond.addAll(second.lowerBody());
        for (ModelPart p : skipped) p.skipDraw = true;
        for (ModelPart p : hiddenInSecond) p.visible = false;
        draw(second, hybrid, matrices, vertexConsumers, light, overlay);
        for (ModelPart p : skipped) p.skipDraw = false;
        for (ModelPart p : hiddenInSecond) p.visible = true;
    }

    private AnthroBeastModel<AbstractClientPlayer> pose(Strain strain, AbstractClientPlayer player, float limbAngle, float limbDistance,
                                                         float tickDelta, float animationProgress, float headYaw, float headPitch) {
        AnthroBeastModel<AbstractClientPlayer> model = modelFor(strain);
        PlayerModel<AbstractClientPlayer> human = getParentModel();
        human.copyPropertiesTo(model);
        model.attackTime = human.attackTime;
        model.riding = human.riding;
        model.young = false;
        model.prepareMobModel(player, limbAngle, limbDistance, tickDelta);
        model.setupAnim(player, limbAngle, limbDistance, animationProgress, headYaw, headPitch);
        return model;
    }

    private static void draw(AnthroBeastModel<AbstractClientPlayer> model, Strain strain, PoseStack matrices,
                             MultiBufferSource vertexConsumers, int light, int overlay) {
        model.renderToBuffer(matrices, vertexConsumers.getBuffer(RenderType.entityCutoutNoCull(AnthroBeastRenderer.texture(strain))), light, overlay);
        model.renderToBuffer(matrices, vertexConsumers.getBuffer(RenderType.eyes(AnthroBeastRenderer.eyes(strain))),
                LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
    }

    /** The second strain of a hybrid player, or null. */
    public static Strain hybridStrain(AbstractClientPlayer player) {
        ClientInfectionState.Entry entry = ClientInfectionState.get(player.getId());
        return entry != null && entry.transformed() && entry.isHybrid() ? entry.hybrid() : null;
    }
}
