package com.latexoutbreak.mixin.client;

import com.latexoutbreak.client.ClientInfectionState;
import com.latexoutbreak.client.LatexPlayerFeature;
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
    /** A transformed player's goo covers their skin, so hide the skin's outer layer (hat, jacket, sleeves, pants). */
    @Inject(method = "setModelPose", at = @At("TAIL"))
    private void latexoutbreak$hideOuterLayers(AbstractClientPlayerEntity player, CallbackInfo ci) {
        ClientInfectionState.Entry entry = ClientInfectionState.get(player.getId());
        if (entry == null || !entry.transformed()) return;
        PlayerEntityModel<AbstractClientPlayerEntity> model = ((PlayerEntityRenderer) (Object) this).getModel();
        model.hat.visible = false;
        model.jacket.visible = false;
        model.leftSleeve.visible = false;
        model.rightSleeve.visible = false;
        model.leftPants.visible = false;
        model.rightPants.visible = false;
    }

    /** In first person, cover the arm with a goo "sleeve". */
    @Inject(method = "renderArm", at = @At("TAIL"))
    private void latexoutbreak$gooArm(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
                                      AbstractClientPlayerEntity player, ModelPart arm, ModelPart sleeve, CallbackInfo ci) {
        ClientInfectionState.Entry entry = ClientInfectionState.get(player.getId());
        if (entry == null || !entry.transformed()) return;
        boolean wasVisible = sleeve.visible;
        sleeve.visible = true;
        sleeve.copyTransform(arm);
        sleeve.render(matrices, vertexConsumers.getBuffer(RenderLayer.getEntityTranslucent(LatexPlayerFeature.skin(entry.strain()))),
                light, OverlayTexture.DEFAULT_UV);
        sleeve.visible = wasVisible;
    }
}
