package com.latexoutbreak.client;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.infection.Strain;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

/**
 * Draws a transformed player's latex body: a goo skin over their own skin, plus ears and a tail
 * (or a fin and tail for the shark strain).
 */
public class LatexPlayerFeature extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
    private final PlayerEntityModel<AbstractClientPlayerEntity> wide;
    private final PlayerEntityModel<AbstractClientPlayerEntity> slim;
    private final ModelPart leftEar, rightEar, tail, fin;

    public LatexPlayerFeature(FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> context) {
        super(context);
        // Slightly inflated so the goo sits just above the normal skin instead of flickering through it.
        Dilation goo = new Dilation(0.06f);
        this.wide = new PlayerEntityModel<>(TexturedModelData.of(PlayerEntityModel.getTexturedModelData(goo, false), 64, 64).createModel(), false);
        this.slim = new PlayerEntityModel<>(TexturedModelData.of(PlayerEntityModel.getTexturedModelData(goo, true), 64, 64).createModel(), true);

        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();
        root.addChild("left_ear", ModelPartBuilder.create().uv(0, 0).cuboid(-1.5f, -4.0f, -0.5f, 3, 4, 1),
                ModelTransform.of(2.5f, -7.5f, 0.0f, 0.0f, 0.0f, 0.25f));
        root.addChild("right_ear", ModelPartBuilder.create().uv(0, 0).mirrored().cuboid(-1.5f, -4.0f, -0.5f, 3, 4, 1),
                ModelTransform.of(-2.5f, -7.5f, 0.0f, 0.0f, 0.0f, -0.25f));
        root.addChild("tail", ModelPartBuilder.create().uv(0, 8).cuboid(-1.0f, -1.0f, 0.0f, 2, 2, 10),
                ModelTransform.of(0.0f, 10.5f, 1.5f, -0.6f, 0.0f, 0.0f));
        root.addChild("fin", ModelPartBuilder.create().uv(16, 0).cuboid(-0.5f, -5.0f, 0.0f, 1, 5, 4),
                ModelTransform.of(0.0f, 4.0f, 2.0f, -0.9f, 0.0f, 0.0f));
        ModelPart parts = TexturedModelData.of(data, 32, 32).createModel();
        this.leftEar = parts.getChild("left_ear");
        this.rightEar = parts.getChild("right_ear");
        this.tail = parts.getChild("tail");
        this.fin = parts.getChild("fin");
    }

    public static Identifier skin(Strain s) { return LatexOutbreak.id("textures/entity/player_" + s.id() + ".png"); }
    private static Identifier parts(Strain s) { return LatexOutbreak.id("textures/entity/parts_" + s.id() + ".png"); }

    @Override
    public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, AbstractClientPlayerEntity player,
                       float limbAngle, float limbDistance, float tickDelta, float animationProgress, float headYaw, float headPitch) {
        if (player.isInvisible()) return;
        ClientInfectionState.Entry entry = ClientInfectionState.get(player.getId());
        if (entry == null || !entry.transformed() || entry.strain() == Strain.NONE) return;
        Strain strain = entry.strain();
        int overlay = LivingEntityRenderer.getOverlay(player, 0.0f);

        // Goo body
        PlayerEntityModel<AbstractClientPlayerEntity> model = player.getSkinTextures().model() == SkinTextures.Model.SLIM ? slim : wide;
        getContextModel().copyBipedStateTo(model);
        model.setVisible(true);
        model.hat.visible = false;
        model.jacket.visible = false;
        model.leftSleeve.visible = false;
        model.rightSleeve.visible = false;
        model.leftPants.visible = false;
        model.rightPants.visible = false;
        model.render(matrices, vertexConsumers.getBuffer(RenderLayer.getEntityTranslucent(skin(strain))), light, overlay);

        VertexConsumer partsBuffer = vertexConsumers.getBuffer(RenderLayer.getEntityCutoutNoCull(parts(strain)));

        // Ears follow the head
        if (strain != Strain.SHARK) {
            matrices.push();
            getContextModel().head.rotate(matrices);
            leftEar.render(matrices, partsBuffer, light, overlay);
            rightEar.render(matrices, partsBuffer, light, overlay);
            matrices.pop();
        }

        // Tail (and fin) follow the body; the tail wags, more when walking
        matrices.push();
        getContextModel().body.rotate(matrices);
        tail.yaw = MathHelper.sin(animationProgress * 0.12f) * (0.15f + limbDistance * 0.35f);
        tail.pitch = player.isInSneakingPose() ? -0.2f : -0.6f + MathHelper.cos(limbAngle * 0.6f) * limbDistance * 0.2f;
        tail.render(matrices, partsBuffer, light, overlay);
        if (strain == Strain.SHARK) fin.render(matrices, partsBuffer, light, overlay);
        matrices.pop();
    }
}
