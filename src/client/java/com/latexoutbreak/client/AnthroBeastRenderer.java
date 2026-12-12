package com.latexoutbreak.client;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.client.model.AnthroBeastModel;
import com.latexoutbreak.client.model.BeastModels;
import com.latexoutbreak.infection.Strain;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.entity.BipedEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/** Renders any latex creature with its generated anthro model, texture and glowing eyes. */
public class AnthroBeastRenderer<T extends MobEntity> extends BipedEntityRenderer<T, AnthroBeastModel<T>> {
    private final Identifier texture;
    private final float scale;

    public AnthroBeastRenderer(EntityRendererFactory.Context ctx, Strain strain, float scale) {
        super(ctx, new AnthroBeastModel<>(BeastModels.create(strain).createModel(), strain), 0.5f * scale);
        this.texture = texture(strain);
        this.scale = scale;
        this.addFeature(new GlowingEyes<>(this, RenderLayer.getEyes(eyes(strain))));
    }

    public static Identifier texture(Strain strain) { return LatexOutbreak.id("textures/entity/" + strain.id() + ".png"); }
    public static Identifier eyes(Strain strain) { return LatexOutbreak.id("textures/entity/" + strain.id() + "_eyes.png"); }

    @Override
    public Identifier getTexture(T entity) { return texture; }

    @Override
    protected void scale(T entity, MatrixStack matrices, float amount) {
        if (scale != 1.0f) matrices.scale(scale, scale, scale);
    }

    @Override
    protected void setupTransforms(T entity, MatrixStack matrices, float animationProgress, float bodyYaw, float tickDelta, float scale) {
        super.setupTransforms(entity, matrices, animationProgress, bodyYaw, tickDelta, scale);
        // Swimmers lean forward into the water.
        float lean = entity.getLeaningPitch(tickDelta);
        if (lean > 0.0f) {
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(MathHelper.lerp(lean, entity.getPitch(), -10.0f - entity.getPitch())));
        }
    }
}
