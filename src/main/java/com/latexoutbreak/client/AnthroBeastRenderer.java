package com.latexoutbreak.client;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.client.model.AnthroBeastModel;
import com.latexoutbreak.client.model.BeastModels;
import com.latexoutbreak.infection.Strain;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;

/** Renders any latex creature with its generated anthro model, texture and glowing eyes. */
public class AnthroBeastRenderer<T extends Mob> extends HumanoidMobRenderer<T, AnthroBeastModel<T>> {
    private final ResourceLocation texture;
    private final float scale;

    public AnthroBeastRenderer(EntityRendererProvider.Context ctx, Strain strain, float scale) {
        super(ctx, new AnthroBeastModel<>(BeastModels.create(strain).bakeRoot(), strain), 0.5f * scale);
        this.texture = texture(strain);
        this.scale = scale;
        this.addLayer(new GlowingEyes<>(this, RenderType.eyes(eyes(strain))));
    }

    public static ResourceLocation texture(Strain strain) { return LatexOutbreak.id("textures/entity/" + strain.id() + ".png"); }
    public static ResourceLocation eyes(Strain strain) { return LatexOutbreak.id("textures/entity/" + strain.id() + "_eyes.png"); }

    @Override
    public ResourceLocation getTextureLocation(T entity) { return texture; }

    @Override
    protected void scale(T entity, PoseStack matrices, float amount) {
        if (scale != 1.0f) matrices.scale(scale, scale, scale);
    }

    @Override
    protected void setupRotations(T entity, PoseStack matrices, float animationProgress, float bodyYaw, float tickDelta, float scale) {
        super.setupRotations(entity, matrices, animationProgress, bodyYaw, tickDelta, scale);
        // Swimmers lean forward into the water.
        float lean = entity.getSwimAmount(tickDelta);
        if (lean > 0.0f) {
            matrices.mulPose(Axis.XP.rotationDegrees(Mth.lerp(lean, entity.getXRot(), -10.0f - entity.getXRot())));
        }
    }
}
