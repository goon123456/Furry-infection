package com.latexoutbreak.client.lab;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.lab.CageEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public class CageRenderer extends GeoEntityRenderer<CageEntity> {
    public CageRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new DefaultedEntityGeoModel<CageEntity>(LatexOutbreak.id("cage")) {
            @Override
            public RenderType getRenderType(CageEntity animatable, ResourceLocation texture) {
                return RenderType.entityCutoutNoCull(texture);
            }
        });
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
        shadowRadius = 0.7f;
    }
}
