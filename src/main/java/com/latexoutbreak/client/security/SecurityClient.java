package com.latexoutbreak.client.security;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.client.model.GasMaskModel;
import com.latexoutbreak.gas.GasRegistry;
import com.latexoutbreak.security.CameraBlockEntity;
import com.latexoutbreak.security.KeypadBlock;
import com.latexoutbreak.security.SecurityRegistry;
import com.latexoutbreak.security.WallDeviceBlock;
import com.latexoutbreak.gas.AirScrubberBlockEntity;
import com.latexoutbreak.gas.VentFanBlock;
import com.latexoutbreak.gas.VentFanBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.common.NeoForge;

/** Client wiring for security systems and goo gas. */
public final class SecurityClient {
    public static final ModelResourceLocation CAMERA_HEAD = model("security_camera_head");
    public static final ModelResourceLocation SCRUBBER_FAN = model("air_scrubber_fan");
    public static final ModelResourceLocation FAN_BLADES = model("vent_fan_blades");
    public static final ModelResourceLocation LOCK_LIGHT = model("lock_light");

    public static ModelResourceLocation model(String name) {
        return ModelResourceLocation.standalone(LatexOutbreak.id("block/" + name));
    }

    public static void init(IEventBus modBus) {
        KeypadBlock.openScreen = (pos, hasCode) -> Minecraft.getInstance().setScreen(new KeypadScreen(pos, hasCode));
        com.latexoutbreak.network.ConsoleStatusPayload.handler = payload -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen instanceof ConsoleScreen screen && screen.pos().equals(payload.pos())) screen.update(payload);
            else mc.setScreen(new ConsoleScreen(payload));
        };
        CameraView.init();
        NeoForge.EVENT_BUS.addListener((RenderGuiLayerEvent.Pre e) -> {
            if (CameraView.active()) e.setCanceled(true);
        });
        modBus.addListener((ModelEvent.RegisterAdditional e) -> {
            e.register(CAMERA_HEAD);
            e.register(SCRUBBER_FAN);
            e.register(FAN_BLADES);
            e.register(LOCK_LIGHT);
        });
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> {
            e.registerEntityRenderer(GasRegistry.GAS_CLOUD.get(), NoopRenderer::new);
            e.registerBlockEntityRenderer(SecurityRegistry.CAMERA_BE.get(), ctx -> (be, partial, pose, buffers, light, overlay) -> {
                BlockState state = be.getBlockState();
                if (!state.hasProperty(WallDeviceBlock.FACING)) return;
                float time = be.getLevel() == null ? 0 : be.getLevel().getGameTime() + partial;
                pose.pushPose();
                facing(pose, state.getValue(WallDeviceBlock.FACING));
                pose.translate(0.5, 10 / 16f, 11 / 16f);
                boolean offline = state.hasProperty(com.latexoutbreak.power.PowerConsumer.OFFLINE) && state.getValue(com.latexoutbreak.power.PowerConsumer.OFFLINE);
                pose.mulPose(Axis.YP.rotationDegrees(offline ? 0 : -CameraBlockEntity.sweep(be.getBlockPos(), time)));
                pose.mulPose(Axis.XP.rotationDegrees(-CameraBlockEntity.TILT));
                pose.translate(-0.5, -10 / 16f, -11 / 16f);
                draw(pose, buffers, state, CAMERA_HEAD, light, overlay, 1, 1, 1);
                pose.popPose();
            });
            e.registerBlockEntityRenderer(GasRegistry.AIR_SCRUBBER_BE.get(), ctx -> (AirScrubberBlockEntity be, float partial, PoseStack pose,
                                                                                    MultiBufferSource buffers, int light, int overlay) -> {
                pose.pushPose();
                pose.translate(0.5, 0, 0.5);
                pose.mulPose(Axis.YP.rotationDegrees(be.angle(partial)));
                pose.translate(-0.5, 0, -0.5);
                draw(pose, buffers, be.getBlockState(), SCRUBBER_FAN, light, overlay, 1, 1, 1);
                pose.popPose();
            });
            e.registerBlockEntityRenderer(GasRegistry.VENT_FAN_BE.get(), ctx -> (VentFanBlockEntity be, float partial, PoseStack pose,
                                                                               MultiBufferSource buffers, int light, int overlay) -> {
                BlockState state = be.getBlockState();
                pose.pushPose();
                pose.translate(0.5, 0.5, 0.5);
                switch (state.getValue(VentFanBlock.FACING)) {
                    case UP -> pose.mulPose(Axis.XP.rotationDegrees(90));
                    case DOWN -> pose.mulPose(Axis.XP.rotationDegrees(-90));
                    case EAST -> pose.mulPose(Axis.YP.rotationDegrees(-90));
                    case SOUTH -> pose.mulPose(Axis.YP.rotationDegrees(180));
                    case WEST -> pose.mulPose(Axis.YP.rotationDegrees(90));
                    default -> { }
                }
                pose.mulPose(Axis.ZP.rotationDegrees(be.angle(partial)));
                pose.translate(-0.5, -0.5, -0.5);
                draw(pose, buffers, state, FAN_BLADES, light, overlay, 1, 1, 1);
                pose.popPose();
            });
        });
        modBus.addListener((RegisterParticleProvidersEvent e) -> e.registerSpriteSet(GasRegistry.GAS_PARTICLE.get(), GasParticle.Provider::new));
        modBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions e) -> e.registerLayerDefinition(GasMaskModel.LAYER, GasMaskModel::create));
        modBus.addListener((EntityRenderersEvent.AddLayers e) -> GasMaskModel.clearCache());
        modBus.addListener((RegisterClientExtensionsEvent e) -> e.registerItem(new IClientItemExtensions() {
            @Override
            public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
                return GasMaskModel.get();
            }
        }, GasRegistry.GAS_MASK.get()));
    }

    /** Turns a model drawn facing north to face {@code facing} (horizontal), around the block centre. */
    public static void facing(PoseStack pose, Direction facing) {
        float r = switch (facing) {
            case EAST -> 90;
            case SOUTH -> 180;
            case WEST -> 270;
            default -> 0;
        };
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-r));
        pose.translate(-0.5, 0, -0.5);
    }

    public static void draw(PoseStack pose, MultiBufferSource buffers, BlockState state, ModelResourceLocation model, int light, int overlay,
                            float r, float g, float b) {
        Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(RenderType.cutout()), state,
                Minecraft.getInstance().getModelManager().getModel(model), r, g, b, light, overlay, ModelData.EMPTY, RenderType.cutout());
    }

    /** Draws a secure door's clearance lamp (front and back) at x, y with the given front and back z, in pixels. */
    public static void lockLight(PoseStack pose, MultiBufferSource buffers, BlockState state, int clearance, float x, float y, float zFront, float zBack,
                                 int overlay) {
        int color = com.latexoutbreak.security.Clearance.of(clearance).color;
        float r = (color >> 16 & 255) / 255f, g = (color >> 8 & 255) / 255f, b = (color & 255) / 255f;
        for (float z : new float[]{zFront, zBack - 0.5f}) {
            pose.pushPose();
            pose.translate(x / 16f, y / 16f, z / 16f);
            draw(pose, buffers, state, LOCK_LIGHT, net.minecraft.client.renderer.LightTexture.FULL_BRIGHT, overlay, r, g, b);
            pose.popPose();
        }
    }

    private SecurityClient() { }
}
