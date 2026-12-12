package com.latexoutbreak.client;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.ZombieEntityRenderer;
import net.minecraft.client.render.entity.feature.EyesFeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.ZombieEntityModel;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.util.Identifier;

/** Renders the land beasts on the humanoid zombie skeleton, with their own skin and glowing eyes. */
public class LatexBeastRenderer extends ZombieEntityRenderer {
    private final Identifier texture;

    public LatexBeastRenderer(EntityRendererFactory.Context ctx, Identifier texture, Identifier eyes) {
        super(ctx);
        this.texture = texture;
        this.addFeature(new GlowingEyes<>(this, RenderLayer.getEyes(eyes)));
    }

    @Override
    public Identifier getTexture(ZombieEntity entity) {
        return texture;
    }

    /** Draws an eye texture at full brightness, so the beasts' eyes shine in the dark. */
    public static class GlowingEyes<T extends ZombieEntity, M extends ZombieEntityModel<T>> extends EyesFeatureRenderer<T, M> {
        private final RenderLayer layer;

        public GlowingEyes(FeatureRendererContext<T, M> context, RenderLayer layer) {
            super(context);
            this.layer = layer;
        }

        @Override
        public RenderLayer getEyesTexture() { return layer; }
    }
}
