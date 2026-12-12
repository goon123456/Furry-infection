package com.latexoutbreak.mixin.client;

import com.latexoutbreak.client.AnthroBeastRenderer;
import com.latexoutbreak.client.LatexPlayerFeature;
import com.latexoutbreak.client.model.AnthroBeastModel;
import com.latexoutbreak.infection.Strain;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderer.class)
public abstract class PlayerEntityRendererMixin {
    /** A transformed player is drawn entirely by LatexPlayerFeature, so hide the human model. */
    @Inject(method = "setModelProperties", at = @At("TAIL"))
    private void latexoutbreak$hideHuman(AbstractClientPlayer player, CallbackInfo ci) {
        if (LatexPlayerFeature.beastStrain(player) == null) return;
        PlayerModel<AbstractClientPlayer> human = ((PlayerRenderer) (Object) this).getModel();
        float p = LatexPlayerFeature.transformProgress(player);
        if (p < 0) {
            human.setAllVisible(false);
            return;
        }
        // Mid-transformation: the parts the goo hasn't reached yet are still human.
        boolean legs = p < LatexPlayerFeature.LEGS_AT, body = p < LatexPlayerFeature.BODY_AT, head = p < LatexPlayerFeature.HEAD_AT;
        human.rightLeg.visible &= legs;
        human.leftLeg.visible &= legs;
        human.rightPants.visible &= legs;
        human.leftPants.visible &= legs;
        human.body.visible &= body;
        human.jacket.visible &= body;
        human.rightArm.visible &= body;
        human.leftArm.visible &= body;
        human.rightSleeve.visible &= body;
        human.leftSleeve.visible &= body;
        human.head.visible &= head;
        human.hat.visible &= head;
    }

    /** First person: draw the beast's arm instead of the (hidden) human one. */
    @Inject(method = "renderHand", at = @At("TAIL"))
    private void latexoutbreak$beastArm(PoseStack matrices, MultiBufferSource vertexConsumers, int light,
                                        AbstractClientPlayer player, ModelPart arm, ModelPart sleeve, CallbackInfo ci) {
        Strain strain = LatexPlayerFeature.beastStrain(player);
        if (strain == null) return;
        PlayerModel<AbstractClientPlayer> human = ((PlayerRenderer) (Object) this).getModel();
        AnthroBeastModel<AbstractClientPlayer> beast = LatexPlayerFeature.modelFor(strain);
        ModelPart beastArm = arm == human.rightArm ? beast.rightArm : beast.leftArm;
        beastArm.copyFrom(arm);
        beastArm.visible = true;
        beastArm.render(matrices, vertexConsumers.getBuffer(RenderType.entityCutoutNoCull(AnthroBeastRenderer.texture(strain))),
                light, OverlayTexture.NO_OVERLAY);
    }
}
