package com.latexoutbreak.client.facility;

import com.latexoutbreak.client.security.SecurityClient;
import com.latexoutbreak.facility.HatchBlock;
import com.latexoutbreak.facility.HatchBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.AABB;

import java.util.List;

/** Draws a floor hatch's lid, wheel and latch. The models are drawn closed, facing north, hinged along the south edge. */
public class HatchRenderer implements BlockEntityRenderer<HatchBlockEntity> {
    private static final float PX = 1 / 16f;
    private static final ModelResourceLocation LID = BigDoorRenderer.model("floor_hatch_lid");
    private static final ModelResourceLocation WHEEL = BigDoorRenderer.model("floor_hatch_wheel");
    private static final ModelResourceLocation LATCH = BigDoorRenderer.model("floor_hatch_latch");

    public static List<ModelResourceLocation> models() {
        return List.of(LID, WHEEL, LATCH);
    }

    @Override
    public void render(HatchBlockEntity hatch, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = hatch.getBlockState();
        if (!(state.getBlock() instanceof HatchBlock)) return;
        float t = hatch.time(partial);
        float spin = phase(t, 0, HatchBlockEntity.WHEEL_END) * 540f;
        float latch = phase(t, HatchBlockEntity.LATCH_START, HatchBlockEntity.LATCH_END) * 3;
        float swing = phase(t, HatchBlockEntity.LATCH_END, HatchBlockEntity.DURATION) * 95f;
        pose.pushPose();
        SecurityClient.facing(pose, state.getValue(HatchBlock.FACING));
        if (state.getValue(HatchBlock.HALF) == Half.BOTTOM) pose.translate(0, -13 * PX, 0);
        // hinge along the top of the south edge
        pose.translate(0, 16 * PX, 15 * PX);
        pose.mulPose(Axis.XP.rotationDegrees(swing));
        pose.translate(0, -16 * PX, -15 * PX);
        SecurityClient.draw(pose, buffers, state, LID, light, overlay, 1, 1, 1);
        pose.pushPose();
        pose.translate(0, 0, latch * PX);
        SecurityClient.draw(pose, buffers, state, LATCH, light, overlay, 1, 1, 1);
        pose.popPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(spin));
        pose.translate(-0.5, 0, -0.5);
        SecurityClient.draw(pose, buffers, state, WHEEL, light, overlay, 1, 1, 1);
        pose.popPose();
    }

    private static float phase(float time, float start, float end) {
        float t = Math.max(0, Math.min(1, (time - start) / (end - start)));
        return t * t * (3 - 2 * t);
    }

    @Override
    public AABB getRenderBoundingBox(HatchBlockEntity hatch) {
        return new AABB(hatch.getBlockPos()).inflate(1);
    }
}
