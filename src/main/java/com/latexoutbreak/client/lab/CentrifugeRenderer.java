package com.latexoutbreak.client.lab;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.lab.CentrifugeBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public class CentrifugeRenderer extends FacingGeoBlockRenderer<CentrifugeBlockEntity> {
    public CentrifugeRenderer() {
        super(new LabRenderers.TranslucentBlockModel<>(LatexOutbreak.id("centrifuge")));
    }

    @Override
    public void render(CentrifugeBlockEntity centrifuge, float partialTick, PoseStack poseStack, MultiBufferSource buffers,
                       int light, int overlay) {
        super.render(centrifuge, partialTick, poseStack, buffers, light, overlay);
        if (centrifuge.isRunning()) return; // the lid hides them while spinning
        for (int i = 0; i < CentrifugeBlockEntity.SLOTS; i++) {
            ItemStack stack = centrifuge.items().get(i);
            if (stack.isEmpty()) continue;
            poseStack.pushPose();
            poseStack.translate(0.5, 0.5, 0.5);
            poseStack.mulPose(Axis.YP.rotationDegrees(45 + 90 * i));
            poseStack.translate(0, 0, 0.17);
            poseStack.mulPose(Axis.XP.rotationDegrees(-20));
            poseStack.scale(0.3f, 0.3f, 0.3f);
            Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, light, overlay,
                    poseStack, buffers, centrifuge.getLevel(), (int) centrifuge.getBlockPos().asLong() + i);
            poseStack.popPose();
        }
    }
}
