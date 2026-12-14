package com.latexoutbreak.client;

import com.latexoutbreak.anim.BeastAction;
import com.latexoutbreak.client.anim.ClientBeastActions;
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
        if (strain == null) return;
        boolean invisible = player.isInvisible(); // armour still shows on an invisible player, as it normally does

        AnthroBeastModel<AbstractClientPlayer> model = pose(strain, player, limbAngle, limbDistance, tickDelta, animationProgress, headYaw, headPitch);
        int overlay = LivingEntityRenderer.getOverlayCoords(player, 0.0f);
        Strain hybrid = hybridStrain(player);
        AnthroBeastModel<AbstractClientPlayer> second = hybrid == null ? null
                : pose(hybrid, player, limbAngle, limbDistance, tickDelta, animationProgress, headYaw, headPitch);

        matrices.pushPose();
        if (model.riding && !player.isPassenger()) matrices.translate(0, 0.6, 0); // sit emote: down onto the ground
        matrices.translate(0, 1.501, 0); // squash around the feet
        AnthroBeastRenderer.squash(player, matrices, tickDelta);
        matrices.translate(0, -1.501, 0);
        float transform = ClientBeastActions.progress(player, BeastAction.TRANSFORM, tickDelta);
        if (transform >= 0) {
            reveal(model, transform);
            if (second != null) reveal(second, transform);
        }
        if (!invisible) drawForm(model, second, strain, hybrid, matrices, vertexConsumers, light, overlay);
        BeastArmor.render(model, strain, player, matrices, vertexConsumers, light);
        if (transform >= 0) {
            unreveal(model);
            if (second != null) unreveal(second);
        }
        matrices.popPose();
    }

    // ---- transformation sequence --------------------------------------------------------------

    /** When each body part has turned to goo during the transformation (0..1). */
    public static final float LEGS_AT = 0.2f, BODY_AT = 0.45f, HEAD_AT = 0.7f;

    /**
     * Shows only the parts the goo has reached so far: legs, then torso and arms, then the head. Ears, tails,
     * wings and the like grow in from nothing at the end. The human model shows the rest (see the renderer mixin).
     */
    private static void reveal(AnthroBeastModel<AbstractClientPlayer> m, float p) {
        m.rightLeg.visible = m.leftLeg.visible = p >= LEGS_AT;
        m.body.visible = m.rightArm.visible = m.leftArm.visible = p >= BODY_AT;
        m.head.visible = p >= HEAD_AT;
        float grow = Math.max(0.01f, Math.min(1, (p - HEAD_AT) / (1 - HEAD_AT)));
        grow = grow * grow * (3 - 2 * grow);
        for (ModelPart part : m.features()) part.xScale = part.yScale = part.zScale = grow;
        for (ModelPart part : m.lowerBody()) {
            if (m.legless()) continue; // a snake's tail is its legs: it arrives with them
            part.xScale = part.yScale = part.zScale = grow;
        }
    }

    private static void unreveal(AnthroBeastModel<AbstractClientPlayer> m) {
        m.rightLeg.visible = m.leftLeg.visible = m.body.visible = m.rightArm.visible = m.leftArm.visible = m.head.visible = true;
        for (ModelPart part : m.features()) part.xScale = part.yScale = part.zScale = 1;
        for (ModelPart part : m.lowerBody()) part.xScale = part.yScale = part.zScale = 1;
    }

    /** For the renderer mixin: how far through the transformation sequence a player is, or -1. */
    public static float transformProgress(AbstractClientPlayer player) {
        return ClientBeastActions.progress(player, BeastAction.TRANSFORM, 0);
    }

    private void drawForm(AnthroBeastModel<AbstractClientPlayer> model, AnthroBeastModel<AbstractClientPlayer> second, Strain strain,
                          Strain hybrid, PoseStack matrices, MultiBufferSource vertexConsumers, int light, int overlay) {
        if (second == null) {
            draw(model, strain, matrices, vertexConsumers, light, overlay);
            return;
        }

        // A hybrid: the dominant strain's head, body and limbs wearing the second strain's ears, horns, fins,
        // wings and tail, each in its own colors. A legless form keeps its serpent tail or tentacles either way.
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
