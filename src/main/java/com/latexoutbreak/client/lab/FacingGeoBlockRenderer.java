package com.latexoutbreak.client.lab;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** Our lab models are built with their front at -Z (north); turn them to face the block's FACING. */
public class FacingGeoBlockRenderer<T extends BlockEntity & GeoAnimatable> extends GeoBlockRenderer<T> {
    public FacingGeoBlockRenderer(GeoModel<T> model) {
        super(model);
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    protected void rotateBlock(Direction facing, PoseStack poseStack) {
        if (facing.getAxis().isHorizontal()) poseStack.mulPose(Axis.YP.rotationDegrees(180f - facing.toYRot()));
    }
}
