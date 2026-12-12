package com.latexoutbreak.client.facility;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.facility.BigDoorBlock;
import com.latexoutbreak.facility.BigDoorBlockEntity;
import com.latexoutbreak.facility.BigDoorType;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.data.ModelData;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws the moving parts of a big door from its block entity. Everything is worked out in "door space": the origin
 * block's corner at 0, +x to the right along the door, +y up, and the side the door was placed from towards +z.
 */
public class BigDoorRenderer implements BlockEntityRenderer<BigDoorBlockEntity> {
    private static final float PX = 1 / 16f;

    public static ModelResourceLocation model(String name) {
        return ModelResourceLocation.standalone(LatexOutbreak.id("block/" + name));
    }

    /** Every standalone model the doors draw, so they can be registered. */
    public static List<ModelResourceLocation> models() {
        List<ModelResourceLocation> out = new ArrayList<>();
        for (boolean secure : new boolean[]{false, true}) {
            out.add(model(BigDoorType.DOUBLE.id(secure) + "_panel_left"));
            out.add(model(BigDoorType.DOUBLE.id(secure) + "_panel_right"));
            out.add(model(BigDoorType.BULKHEAD.id(secure) + "_hatch"));
            for (int c = 0; c < 3; c++) {
                for (int r = 0; r < 3; r++) out.add(model(BigDoorType.BLAST.id(secure) + "_panel_" + c + "_" + r));
            }
            out.add(model(BigDoorType.SHUTTER.id(secure) + "_slat"));
            out.add(model(BigDoorType.SHUTTER.id(secure) + "_bar"));
        }
        out.add(model("bulkhead_wheel"));
        out.add(model("bulkhead_bolt"));
        out.add(model("blast_door_beacon"));
        out.add(model("blast_door_beacon_lit"));
        return out;
    }

    @Override
    public void render(BigDoorBlockEntity door, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = door.getBlockState();
        if (!(state.getBlock() instanceof BigDoorBlock block)) return;
        BigDoorType type = block.type();
        String id = type.id(block.secure());
        float t = door.time(partial);
        Part part = (name, l) -> {
            var models = Minecraft.getInstance().getModelManager();
            Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(pose.last(),
                    buffers.getBuffer(RenderType.cutout()), state, models.getModel(model(name)), 1f, 1f, 1f, l, overlay,
                    ModelData.EMPTY, RenderType.cutout());
        };

        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-yRot(state.getValue(BigDoorBlock.FACING))));
        pose.translate(-0.5, 0, -0.5);
        switch (type) {
            case DOUBLE -> {
                float slide = BigDoorBlockEntity.phase(t, 0, type.duration) * 15 * PX;
                at(pose, -slide, 0, 0, () -> part.draw(id + "_panel_left", light));
                at(pose, 1 + slide, 0, 0, () -> part.draw(id + "_panel_right", light));
            }
            case BULKHEAD -> bulkhead(pose, part, id, t, light, type);
            case BLAST -> blast(door, pose, part, id, t, light, partial, type);
            case SHUTTER -> shutter(pose, part, id, t, light, state.getValue(BigDoorBlock.WIDTH), type);
        }
        if (block.secure()) {
            // clearance lamp on the right-hand jamb, front and back
            float x = state.getValue(BigDoorBlock.WIDTH) * 16 - 2.5f;
            float[] z = switch (type) {
                case BULKHEAD -> new float[]{11, 4};
                case BLAST -> new float[]{13, 3};
                default -> new float[]{10, 6};
            };
            com.latexoutbreak.client.security.SecurityClient.lockLight(pose, buffers, state,
                    state.getValue(com.latexoutbreak.security.SecureAccess.CLEARANCE), x, 18, z[0], z[1], overlay);
        }
        pose.popPose();
    }

    private static void bulkhead(PoseStack pose, Part part, String id, float t, int light, BigDoorType type) {
        float spin = BigDoorBlockEntity.phase(t, 0, BigDoorBlockEntity.WHEEL_END) * 720f;
        float bolts = BigDoorBlockEntity.phase(t, BigDoorBlockEntity.BOLTS_START, BigDoorBlockEntity.BOLTS_END) * 3 * PX;
        float swing = BigDoorBlockEntity.phase(t, BigDoorBlockEntity.BOLTS_END, type.duration) * 105f;
        pose.pushPose();
        // The hinge runs up the left edge of the hatch, on its front face.
        pose.translate(2 * PX, 0, 11 * PX);
        pose.mulPose(Axis.YP.rotationDegrees(-swing));
        pose.translate(-2 * PX, 0, -11 * PX);
        part.draw(id + "_hatch", light);
        // Four locking bolts poke out of the rim into the frame until they're drawn in.
        for (int i = 0; i < 4; i++) {
            pose.pushPose();
            pose.translate(1, 1, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(i * 90 + 45));
            pose.translate(-bolts, 0, 0);
            part.draw("bulkhead_bolt", light);
            pose.popPose();
        }
        pose.pushPose();
        pose.translate(1, 1, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(-spin));
        part.draw("bulkhead_wheel", light);
        pose.popPose();
        pose.popPose();
    }

    private static void blast(BigDoorBlockEntity door, PoseStack pose, Part part, String id, float t, int light, float partial,
                              BigDoorType type) {
        float rise = BigDoorBlockEntity.phase(t, BigDoorBlockEntity.BLAST_WARNING, type.duration) * 3;
        // A little shudder while the motors strain.
        boolean moving = door.moving();
        float shake = moving && t > BigDoorBlockEntity.BLAST_WARNING ? (float) Math.sin((t + partial) * 2.7) * 0.25f * PX : 0;
        for (int c = 0; c < 3; c++) {
            for (int r = 0; r < 3; r++) {
                int cc = c;
                int rr = r;
                at(pose, c + shake, r + rise, 0, () -> part.draw(id + "_panel_" + cc + "_" + rr, light));
            }
        }
        // Spinning warning beacons on the top corners of the frame while it moves.
        float time = (door.getLevel() == null ? 0 : door.getLevel().getGameTime() % 360) + partial;
        for (float x : new float[]{1.5f * PX, 3 - 1.5f * PX}) {
            pose.pushPose();
            pose.translate(x, 44 * PX, 15 * PX);
            if (moving) pose.mulPose(Axis.YP.rotationDegrees(time * 24));
            pose.translate(-0.5, 0, -0.5);
            part.draw(moving ? "blast_door_beacon_lit" : "blast_door_beacon", moving ? LightTexture.FULL_BRIGHT : light);
            pose.popPose();
        }
    }

    private static void shutter(PoseStack pose, Part part, String id, float t, int light, int width, BigDoorType type) {
        // A 4 px bottom bar and twelve 3 px slats fill the 40 px under the housing; they roll up into it as it opens.
        float lift = BigDoorBlockEntity.phase(t, 0, type.duration) * 36;
        for (int c = 0; c < width; c++) {
            at(pose, c, lift * PX, 0, () -> part.draw(id + "_bar", light));
            for (int i = 0; i < 12; i++) {
                float bottom = 4 + 3 * i + lift;
                if (bottom >= 40) break;
                at(pose, c, bottom * PX, 0, () -> part.draw(id + "_slat", light));
            }
        }
    }

    private static void at(PoseStack pose, float x, float y, float z, Runnable draw) {
        pose.pushPose();
        pose.translate(x, y, z);
        draw.run();
        pose.popPose();
    }

    private static float yRot(Direction facing) {
        return switch (facing) {
            case EAST -> 90;
            case SOUTH -> 180;
            case WEST -> 270;
            default -> 0;
        };
    }

    @Override
    public AABB getRenderBoundingBox(BigDoorBlockEntity door) {
        return new AABB(door.getBlockPos()).inflate(5);
    }

    @Override
    public boolean shouldRenderOffScreen(BigDoorBlockEntity door) {
        return true;
    }

    @FunctionalInterface
    private interface Part {
        void draw(String name, int light);
    }
}
