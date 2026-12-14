package com.latexoutbreak.mixin.client;

import com.latexoutbreak.client.BeastArmor;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidArmorLayer.class)
public abstract class HumanoidArmorLayerMixin {
    /**
     * A transformed player's armour is drawn fitted to the beast body (BeastArmor), not as a human-shaped shell.
     * Current NeoForge draws each piece through the long form of this method; older 1.21.1 builds only have the
     * short one. Each hook is optional so that either build loads.
     */
    @Inject(method = "renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;"
            + "Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;I"
            + "Lnet/minecraft/client/model/HumanoidModel;FFFFFF)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void latexoutbreak$fittedArmor(PoseStack poseStack, MultiBufferSource buffers, LivingEntity entity, EquipmentSlot slot,
                                           int light, HumanoidModel<?> model, float limbSwing, float limbSwingAmount,
                                           float partialTick, float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        if (entity instanceof AbstractClientPlayer player && BeastArmor.handles(player, slot)) ci.cancel();
    }

    @Inject(method = "renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;"
            + "Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;I"
            + "Lnet/minecraft/client/model/HumanoidModel;)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void latexoutbreak$fittedArmorOld(PoseStack poseStack, MultiBufferSource buffers, LivingEntity entity, EquipmentSlot slot,
                                              int light, HumanoidModel<?> model, CallbackInfo ci) {
        if (entity instanceof AbstractClientPlayer player && BeastArmor.handles(player, slot)) ci.cancel();
    }
}
