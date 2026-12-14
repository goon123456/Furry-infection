package com.latexoutbreak.client;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.anim.BeastAction;
import com.latexoutbreak.client.anim.BeastAnimator;
import com.latexoutbreak.client.anim.ClientBeastActions;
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
    protected void scale(T entity, PoseStack matrices, float partial) {
        if (scale != 1.0f) matrices.scale(scale, scale, scale);
        // Vanilla tints a dying mob red until it vanishes. These take their time dying: a flash, then their own colour.
        model.plain = entity.deathTime > 5;
        float[] v = variety(entity);
        matrices.scale(v[1], v[0], v[1]);
        squash(entity, matrices, partial);
        // Sitting pets drop down so their outstretched legs rest on the ground.
        if (entity instanceof net.minecraft.world.entity.TamableAnimal pet && pet.isInSittingPose()) matrices.translate(0, 0.6, 0);
    }

    /**
     * No two creatures are quite the same size: each is a little taller or shorter (up to 7%) and bulkier or
     * leaner (up to 6% more or less on top of the height), fixed for its whole life by its UUID.
     * Returns {height, width} multipliers.
     */
    public static float[] variety(net.minecraft.world.entity.Entity entity) {
        long bits = entity.getUUID().getLeastSignificantBits() ^ entity.getUUID().getMostSignificantBits();
        float a = ((bits & 0xFFFF) / 65535f) * 2 - 1;          // -1..1
        float b = (((bits >>> 16) & 0xFFFF) / 65535f) * 2 - 1;  // -1..1
        float height = 1 + a * 0.07f;
        float width = height * (1 + b * 0.06f);
        return new float[]{height, width};
    }

    /** Whole-body squash and stretch: melting into and bursting out of a puddle, pulsing, melting on death. */
    public static void squash(net.minecraft.world.entity.LivingEntity entity, PoseStack matrices, float partial) {
        float flat = 0.06f, wide = 1.5f;
        float sy = 1, sxz = 1;
        float melt = ClientBeastActions.progress(entity, BeastAction.MELT, partial);
        float spring = ClientBeastActions.progress(entity, BeastAction.SPRING, partial);
        if (melt >= 0) {
            float t = melt * melt;
            sy = Mth.lerp(t, 1, flat);
            sxz = Mth.lerp(t, 1, wide);
        } else if (spring >= 0) {
            sy = spring < 0.6f ? Mth.lerp(spring / 0.6f, flat, 1.18f) : Mth.lerp((spring - 0.6f) / 0.4f, 1.18f, 1f);
            sxz = spring < 0.6f ? Mth.lerp(spring / 0.6f, wide, 0.88f) : Mth.lerp((spring - 0.6f) / 0.4f, 0.88f, 1f);
        } else if (entity instanceof com.latexoutbreak.entity.AbstractLatexBeast beast && beast.isSqueezing()) {
            // Squeezed down to fit through a vent.
            sy = 0.42f;
            sxz = 1.15f;
        } else if (entity instanceof com.latexoutbreak.entity.LatexBeast beast && beast.isDisguised()) {
            // An ambusher lying in wait, squashed flat into a puddle of goo; it quivers now and then.
            float q = Mth.sin((entity.tickCount + partial) * 0.2f) * 0.01f;
            sy = flat + q;
            sxz = wide - q;
        }

        float absorb = ClientBeastActions.progress(entity, BeastAction.ABSORB, partial);
        if (absorb >= 0) {
            float pulse = Mth.sin(absorb * Mth.PI * 6) * 0.07f * Mth.sin(absorb * Mth.PI);
            sy *= 1 + pulse;
            sxz *= 1 + pulse;
        }
        float grow = ClientBeastActions.progress(entity, BeastAction.GROW, partial);
        if (grow >= 0) {
            float pulse = Mth.sin(grow * Mth.PI * 5) * 0.06f * Mth.sin(grow * Mth.PI);
            sy *= 1 - pulse;
            sxz *= 1 + pulse;
        }
        float hatch = ClientBeastActions.progress(entity, BeastAction.HATCH, partial);
        if (hatch >= 0) {
            float t = Math.min(1, hatch * 1.4f);
            sy *= Mth.lerp(t, 0.5f, 1);
            sxz *= Mth.lerp(t, 1.25f, 1);
        }
        if (entity.deathTime > 0) {
            // Death: once it's down on its knees (see BeastAnimator) the body pours out into a puddle.
            float d = Mth.clamp((BeastAnimator.dying(entity, partial) - 0.48f) / 0.52f, 0, 1);
            d = d * d * (3 - 2 * d);
            float ripple = Mth.sin(d * 9f) * 0.03f * d * (1 - d) * 4;
            sy *= 1 - 0.93f * d;
            sxz *= 1 + 0.7f * d + ripple;
        }
        if (sy != 1 || sxz != 1) matrices.scale(sxz, sy, sxz);
    }

    /** Creatures melt when they die rather than toppling over (see {@link #squash}). */
    @Override
    protected float getFlipDegrees(T entity) { return 0; }

    @Override
    protected void setupRotations(T entity, PoseStack matrices, float animationProgress, float bodyYaw, float tickDelta, float scale) {
        super.setupRotations(entity, matrices, animationProgress, bodyYaw, tickDelta, scale);
        // Swimmers lean forward into the water.
        float lean = entity.getSwimAmount(tickDelta);
        if (lean > 0.0f) {
            matrices.mulPose(Axis.XP.rotationDegrees(Mth.lerp(lean, entity.getXRot(), -10.0f - entity.getXRot())));
        }
        // The whole body tips into its own acceleration and banks into turns, pivoting at the feet. The model
        // keeps the head level through it (BeastAnimator.balance).
        BeastAnimator.Mood mood = BeastAnimator.peek(entity);
        if (mood != null && entity.deathTime == 0) {
            if (mood.lean() != 0) matrices.mulPose(Axis.XP.rotation(-mood.lean()));
            if (mood.bank() != 0) matrices.mulPose(Axis.ZP.rotation(mood.bank()));
        }
    }
}
