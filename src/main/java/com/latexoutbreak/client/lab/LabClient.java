package com.latexoutbreak.client.lab;

import com.latexoutbreak.lab.Capture;
import com.latexoutbreak.lab.LabRegistry;
import com.latexoutbreak.lab.SerumVialItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Client wiring for the lab: renderers, vial tint and the knocked-out pose. */
public final class LabClient {
    public static void init(IEventBus modBus) {
        modBus.addListener(LabClient::registerRenderers);
        modBus.addListener(LabClient::itemColors);
        NeoForge.EVENT_BUS.addListener(LabClient::preRender);
        NeoForge.EVENT_BUS.addListener(LabClient::postRender);
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(LabRegistry.CRYO_CHAMBER_BE.get(), ctx -> new CryoChamberRenderer());
        event.registerBlockEntityRenderer(LabRegistry.CENTRIFUGE_BE.get(), ctx -> new CentrifugeRenderer());
        event.registerBlockEntityRenderer(LabRegistry.VIAL_RACK_BE.get(), VialRackRenderer::new);
        event.registerEntityRenderer(LabRegistry.CAGE.get(), CageRenderer::new);
        event.registerEntityRenderer(LabRegistry.TRAP_DART.get(), ThrownItemRenderer::new);
    }

    private static void itemColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, tint) -> tint == 0
                ? FastColor.ARGB32.opaque(SerumVialItem.strain(stack).liquidColor())
                : -1, LabRegistry.SERUM_VIAL.get());
    }

    /** Knocked-out creatures and players lie on their side (unless something is carrying them, like a cage). */
    private static boolean lyingDown(LivingEntity entity) {
        return Capture.isKnockedOut(entity) && !entity.isPassenger() && !entity.isSleeping();
    }

    private static void preRender(RenderLivingEvent.Pre<?, ?> event) {
        LivingEntity entity = event.getEntity();
        if (!lyingDown(entity)) return;
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        float yaw = entity.yBodyRot;
        pose.translate(0, Math.min(0.35f, entity.getBbWidth() * 0.5f), 0);
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        pose.mulPose(Axis.ZP.rotationDegrees(90));
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
    }

    private static void postRender(RenderLivingEvent.Post<?, ?> event) {
        if (lyingDown(event.getEntity())) event.getPoseStack().popPose();
    }

    private LabClient() { }
}
