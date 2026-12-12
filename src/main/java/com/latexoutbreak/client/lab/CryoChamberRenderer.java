package com.latexoutbreak.client.lab;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.lab.CryoChamberBlock;
import com.latexoutbreak.lab.CryoChamberBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import com.mojang.blaze3d.vertex.VertexConsumer;

public class CryoChamberRenderer extends FacingGeoBlockRenderer<CryoChamberBlockEntity> {
    public CryoChamberRenderer() {
        super(new LabRenderers.TranslucentBlockModel<>(LatexOutbreak.id("cryo_chamber")));
    }

    @Override
    public void preRender(PoseStack poseStack, CryoChamberBlockEntity animatable, BakedGeoModel model,
                          MultiBufferSource bufferSource, VertexConsumer buffer, boolean isReRender, float partialTick,
                          int packedLight, int packedOverlay, int colour) {
        model.getBone("frost").ifPresent(bone -> bone.setHidden(!animatable.showsFrost()));
        super.preRender(poseStack, animatable, model, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay, colour);
    }

    @Override
    public void render(CryoChamberBlockEntity chamber, float partialTick, PoseStack poseStack, MultiBufferSource buffers,
                       int light, int overlay) {
        Entity mob = chamber.renderMob();
        if (mob != null) {
            Direction facing = chamber.getBlockState().getValue(CryoChamberBlock.FACING);
            EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
            poseStack.pushPose();
            poseStack.translate(0.5, 0.0625, 0.5);
            float scale = Math.min(1f, 1.85f / Math.max(0.5f, mob.getBbHeight()));
            poseStack.scale(scale, scale, scale);
            poseStack.mulPose(Axis.YP.rotationDegrees(0)); // entity yaw already set to face out
            dispatcher.render(mob, 0, 0, 0, 0f, 0f, poseStack, buffers, light);
            poseStack.popPose();
        }
        super.render(chamber, partialTick, poseStack, buffers, light, overlay);
    }

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox(CryoChamberBlockEntity chamber) {
        return chamber.renderBox();
    }

    @Override
    public boolean shouldRenderOffScreen(CryoChamberBlockEntity blockEntity) {
        return true;
    }
}
