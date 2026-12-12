package com.latexoutbreak.client;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.world.entity.Entity;

/** Draws an eye texture at full brightness, so the beasts' eyes shine in the dark. */
public class GlowingEyes<T extends Entity, M extends EntityModel<T>> extends EyesLayer<T, M> {
    private final RenderType layer;

    public GlowingEyes(RenderLayerParent<T, M> context, RenderType layer) {
        super(context);
        this.layer = layer;
    }

    @Override
    public RenderType renderType() { return layer; }
}
