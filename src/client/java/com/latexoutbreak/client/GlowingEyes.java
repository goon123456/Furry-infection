package com.latexoutbreak.client;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.entity.feature.EyesFeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.entity.Entity;

/** Draws an eye texture at full brightness, so the beasts' eyes shine in the dark. */
public class GlowingEyes<T extends Entity, M extends EntityModel<T>> extends EyesFeatureRenderer<T, M> {
    private final RenderLayer layer;

    public GlowingEyes(FeatureRendererContext<T, M> context, RenderLayer layer) {
        super(context);
        this.layer = layer;
    }

    @Override
    public RenderLayer getEyesTexture() { return layer; }
}
