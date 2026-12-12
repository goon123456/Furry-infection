package com.latexoutbreak.mixin.client;

import com.latexoutbreak.client.AnthroBeastRenderer;
import com.latexoutbreak.client.LatexPlayerFeature;
import com.latexoutbreak.client.model.AnthroBeastModel;
import com.latexoutbreak.infection.Strain;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntityRenderer.class)
public abstract class PlayerEntityRendererMixin {
    /** A transformed player is drawn entirely by LatexPlayerFeature, so hide the human model. */
    @Inject(method = "setModelPose", at = @At("TAIL"))
    private void latexoutbreak$hideHuman(AbstractClientPlayerEntity player, CallbackInfo ci) {
        if (LatexPlayerFeature.beastStrain(player) == null) return;
        ((PlayerEntityRenderer) (Object) this).getModel().setVisible(false);
    }

    /** First person: draw the beast's arm instead of the (hidden) human one. */
    @Inject(method = "renderArm", at = @At("TAIL"))
    private void latexoutbreak$beastArm(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
                                        AbstractClientPlayerEntity player, ModelPart arm, ModelPart sleeve, CallbackInfo ci) {
        Strain strain = LatexPlayerFeature.beastStrain(player);
        if (strain == null) return;
        PlayerEntityModel<AbstractClientPlayerEntity> human = ((PlayerEntityRenderer) (Object) this).getModel();
        AnthroBeastModel<AbstractClientPlayerEntity> beast = LatexPlayerFeature.modelFor(strain);
        ModelPart beastArm = arm == human.rightArm ? beast.rightArm : beast.leftArm;
        beastArm.copyTransform(arm);
        beastArm.visible = true;
        beastArm.render(matrices, vertexConsumers.getBuffer(RenderLayer.getEntityCutoutNoCull(AnthroBeastRenderer.texture(strain))),
                light, OverlayTexture.DEFAULT_UV);
    }
}
