package com.latexoutbreak.client.facility;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.facility.SlidingDoorBlock;
import com.latexoutbreak.facility.SlidingDoorBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.data.ModelData;

/** Draws a sliding door's two panels, slid apart by how open the door is. */
public class SlidingDoorRenderer implements BlockEntityRenderer<SlidingDoorBlockEntity> {
    /** How far each panel slides: almost its whole width, into the wall. */
    private static final float SLIDE = 7.5f / 16f;

    public static ModelResourceLocation panel(String door, String side) {
        return ModelResourceLocation.standalone(LatexOutbreak.id("block/" + door + "_panel_" + side));
    }

    @Override
    public void render(SlidingDoorBlockEntity door, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = door.getBlockState();
        if (!(state.getBlock() instanceof SlidingDoorBlock block)) return;
        String name = block.needsKeycard() ? "security_door" : "lab_door";
        float slide = door.openAmount(partial) * SLIDE;

        pose.pushPose();
        if (state.getValue(SlidingDoorBlock.FACING).getAxis() == Direction.Axis.X) {
            pose.translate(0.5, 0, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(90));
            pose.translate(-0.5, 0, -0.5);
        }
        var renderer = Minecraft.getInstance().getBlockRenderer().getModelRenderer();
        var models = Minecraft.getInstance().getModelManager();
        for (String side : new String[]{"left", "right"}) {
            BakedModel model = models.getModel(panel(name, side));
            pose.pushPose();
            pose.translate(side.equals("left") ? -slide : slide, 0, 0);
            renderer.renderModel(pose.last(), buffers.getBuffer(RenderType.cutout()), state, model, 1f, 1f, 1f, light, overlay,
                    ModelData.EMPTY, RenderType.cutout());
            pose.popPose();
        }
        if (block.needsKeycard()) {
            com.latexoutbreak.client.security.SecurityClient.lockLight(pose, buffers, state,
                    state.getValue(com.latexoutbreak.security.SecureAccess.CLEARANCE), 14, 18, 10, 6, overlay);
        }
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(SlidingDoorBlockEntity door) {
        return new AABB(door.getBlockPos()).inflate(1, 0, 1).expandTowards(0, 1, 0);
    }
}
