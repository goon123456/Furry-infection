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
        this(ctx, BeastModels.create(strain), strain, strain.id(), scale);
    }

    /** For creatures that aren't strains, like the lumen otter: their own model and textures/entity/{name}.png. */
    public AnthroBeastRenderer(EntityRendererProvider.Context ctx, net.minecraft.client.model.geom.builders.LayerDefinition model,
                               Strain look, String name, float scale) {
        super(ctx, new AnthroBeastModel<>(model.bakeRoot(), look), 0.5f * scale);
        this.texture = LatexOutbreak.id("textures/entity/" + name + ".png");
        this.scale = scale;
        this.addLayer(new GlowingEyes<>(this, RenderType.eyes(LatexOutbreak.id("textures/entity/" + name + "_eyes.png"))));
    }

    public static ResourceLocation texture(Strain strain) { return LatexOutbreak.id("textures/entity/" + strain.id() + ".png"); }
    public static ResourceLocation eyes(Strain strain) { return LatexOutbreak.id("textures/entity/" + strain.id() + "_eyes.png"); }

    @Override
    public ResourceLocation getTextureLocation(T entity) { return texture; }

    @Override
    protected void scale(T entity, PoseStack matrices, float amount) {
        if (scale != 1.0f) matrices.scale(scale, scale, scale);
        // An ambusher lying in wait is squashed flat into a puddle of goo.
        if (entity instanceof com.latexoutbreak.entity.LatexBeast beast && beast.isDisguised()) matrices.scale(1.5f, 0.06f, 1.5f);
        // Sitting pets drop down so their outstretched legs rest on the ground.
        if (entity instanceof net.minecraft.world.entity.TamableAnimal pet && pet.isInSittingPose()) matrices.translate(0, 0.6, 0);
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
