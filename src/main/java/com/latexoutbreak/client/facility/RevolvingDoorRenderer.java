package com.latexoutbreak.client.facility;

import com.latexoutbreak.facility.RevolvingDoorBlock;
import com.latexoutbreak.facility.RevolvingDoorBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.data.ModelData;

import java.util.List;

/**
 * Draws a revolving door: the drum (metal and glass, drawn for walking through along Z and turned for X) and the four
 * wings, which turn with the block entity's angle. Everything is drawn around the middle block, centre at (8, 8).
 */
public class RevolvingDoorRenderer implements BlockEntityRenderer<RevolvingDoorBlockEntity> {
    private static final ModelResourceLocation FRAME = BigDoorRenderer.model("revolving_door_frame");
    private static final ModelResourceLocation GLASS = BigDoorRenderer.model("revolving_door_glass");
    private static final ModelResourceLocation WING = BigDoorRenderer.model("revolving_door_wing");
    private static final ModelResourceLocation WING_GLASS = BigDoorRenderer.model("revolving_door_wing_glass");

    public static List<ModelResourceLocation> models() {
        return List.of(FRAME, GLASS, WING, WING_GLASS);
    }

    @Override
    public void render(RevolvingDoorBlockEntity door, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = door.getBlockState();
        if (!(state.getBlock() instanceof RevolvingDoorBlock)) return;
        pose.pushPose();
        if (state.getValue(RevolvingDoorBlock.AXIS) == Direction.Axis.X) {
            pose.translate(0.5, 0, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(90));
            pose.translate(-0.5, 0, -0.5);
        }
        draw(pose, buffers, state, FRAME, light, overlay, RenderType.cutout());
        draw(pose, buffers, state, GLASS, light, overlay, RenderType.translucent());
        pose.popPose();
        float angle = door.angle(partial);
        for (int k = 0; k < 4; k++) {
            pose.pushPose();
            pose.translate(0.5, 0, 0.5);
            // models point +x; a wing at angle a points along (cos a, sin a) in x/z
            pose.mulPose(Axis.YP.rotationDegrees(-(angle + 90 * k)));
            pose.translate(-0.5, 0, -0.5);
            draw(pose, buffers, state, WING, light, overlay, RenderType.cutout());
            draw(pose, buffers, state, WING_GLASS, light, overlay, RenderType.translucent());
            pose.popPose();
        }
    }

    private static void draw(PoseStack pose, MultiBufferSource buffers, BlockState state, ModelResourceLocation model, int light, int overlay,
                             RenderType type) {
        Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(type), state,
                Minecraft.getInstance().getModelManager().getModel(model), 1f, 1f, 1f, light, overlay, ModelData.EMPTY, type);
    }

    @Override
    public AABB getRenderBoundingBox(RevolvingDoorBlockEntity door) {
        return new AABB(door.getBlockPos()).inflate(2);
    }

    @Override
    public boolean shouldRenderOffScreen(RevolvingDoorBlockEntity door) {
        return true;
    }
}
