package com.latexoutbreak.client.lab;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.lab.CryoChamberBlock;
import com.latexoutbreak.lab.CryoChamberBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.cache.object.BakedGeoModel;

/**
 * Draws the 2x2x3 pod around the centre of its footprint (the block entity sits in one corner) and the frozen
 * creature standing in the middle of it.
 */
public class CryoChamberRenderer extends FacingGeoBlockRenderer<CryoChamberBlockEntity> {
    private static final float INNER_HEIGHT = 2.15f;
    private static final float INNER_WIDTH = 1.5f;

    public CryoChamberRenderer() {
        super(new LabRenderers.TranslucentBlockModel<>(LatexOutbreak.id("cryo_chamber")));
    }

    /** From the master block's bottom centre to the footprint's bottom centre. */
    private static Vec3 offset(Direction facing) {
        return Vec3.atLowerCornerOf(CryoChamberBlock.left(facing).getNormal())
                .add(Vec3.atLowerCornerOf(CryoChamberBlock.back(facing).getNormal())).scale(0.5);
    }

    @Override
    protected void rotateBlock(Direction facing, PoseStack poseStack) {
        Vec3 off = offset(facing);
        poseStack.translate(off.x, 0, off.z);
        super.rotateBlock(facing, poseStack);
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
            Vec3 off = offset(facing);
            poseStack.pushPose();
            poseStack.translate(0.5 + off.x, 0.25, 0.5 + off.z);
            float scale = Math.min(1f, Math.min(INNER_HEIGHT / Math.max(0.3f, mob.getBbHeight()),
                    INNER_WIDTH / Math.max(0.3f, mob.getBbWidth())));
            poseStack.scale(scale, scale, scale);
            // A slow bob, as if floating in the coolant.
            float t = (chamber.getLevel().getGameTime() + partialTick) / 40f;
            poseStack.translate(0, Math.sin(t) * 0.03, 0);
            poseStack.mulPose(Axis.YP.rotationDegrees(0));
            Minecraft.getInstance().getEntityRenderDispatcher().render(mob, 0, 0, 0, 0f, 0f, poseStack, buffers, light);
            poseStack.popPose();
        }
        super.render(chamber, partialTick, poseStack, buffers, light, overlay);
    }

    @Override
    public AABB getRenderBoundingBox(CryoChamberBlockEntity chamber) {
        return chamber.renderBox();
    }

    @Override
    public boolean shouldRenderOffScreen(CryoChamberBlockEntity blockEntity) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 96;
    }
}
