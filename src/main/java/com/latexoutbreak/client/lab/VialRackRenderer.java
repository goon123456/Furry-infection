package com.latexoutbreak.client.lab;

import com.latexoutbreak.lab.VialRackBlock;
import com.latexoutbreak.lab.VialRackBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Draws the vials standing in the rack's six holes (two rows of three). */
public class VialRackRenderer implements BlockEntityRenderer<VialRackBlockEntity> {
    public VialRackRenderer(BlockEntityRendererProvider.Context ctx) { }

    @Override
    public void render(VialRackBlockEntity rack, float partialTick, PoseStack poseStack, MultiBufferSource buffers,
                       int light, int overlay) {
        Direction facing = rack.getBlockState().getValue(VialRackBlock.FACING);
        for (int i = 0; i < VialRackBlockEntity.SLOTS; i++) {
            ItemStack stack = rack.items().get(i);
            if (stack.isEmpty()) continue;
            int col = i % 3, row = i / 3;
            poseStack.pushPose();
            poseStack.translate(0.5, 0, 0.5);
            poseStack.mulPose(Axis.YP.rotationDegrees(180f - facing.toYRot()));
            poseStack.translate((col - 1) * 0.25, 0.194, row == 0 ? -0.09 : 0.09);
            poseStack.scale(0.75f, 0.75f, 0.75f);
            Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.GROUND, light, overlay,
                    poseStack, buffers, rack.getLevel(), (int) rack.getBlockPos().asLong() + i);
            poseStack.popPose();
        }
    }
}
