package com.latexoutbreak.client;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.entity.GooSharkEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.entity.BipedEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.model.DrownedEntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/** Uses the drowned's swimming model so the shark leans forward and swims properly. */
public class GooSharkRenderer extends BipedEntityRenderer<GooSharkEntity, DrownedEntityModel<GooSharkEntity>> {
    private static final Identifier TEXTURE = LatexOutbreak.id("textures/entity/goo_shark.png");
    private static final Identifier EYES = LatexOutbreak.id("textures/entity/goo_shark_eyes.png");

    public GooSharkRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new DrownedEntityModel<>(ctx.getPart(EntityModelLayers.DROWNED)), 0.5f);
        this.addFeature(new LatexBeastRenderer.GlowingEyes<>(this, RenderLayer.getEyes(EYES)));
    }

    @Override
    public Identifier getTexture(GooSharkEntity entity) {
        return TEXTURE;
    }

    @Override
    protected void setupTransforms(GooSharkEntity entity, MatrixStack matrices, float animationProgress, float bodyYaw, float tickDelta, float scale) {
        super.setupTransforms(entity, matrices, animationProgress, bodyYaw, tickDelta, scale);
        float lean = entity.getLeaningPitch(tickDelta);
        if (lean > 0.0f) {
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(MathHelper.lerp(lean, entity.getPitch(), -10.0f - entity.getPitch())));
        }
    }
}
