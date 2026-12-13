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
    private static final String[] JAW_PARTS = {"tl", "tr", "bl", "br"};
    private static final int RED = 0xFF3828;
    private static final int AMBER = 0xFFA020;
    private static final int GREEN = 0x40FF70;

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
        for (boolean secure : new boolean[]{false, true}) {
            out.add(model(BigDoorType.IRIS.id(secure) + "_blade"));
            for (String q : JAW_PARTS) out.add(model(BigDoorType.JAW.id(secure) + "_panel_" + q));
            out.add(model(BigDoorType.VAULT.id(secure) + "_body"));
            out.add(model(BigDoorType.CELL.id(secure) + "_panel"));
            out.add(model(BigDoorType.AIRLOCK.id(secure) + "_panel"));
        }
        for (String m : new String[]{"vault_handle", "vault_bolt", "vault_arm", "cell_rod", "cell_clamp", "airlock_latch",
                "elevator_door_fast_left", "elevator_door_fast_right", "elevator_door_slow_left", "elevator_door_slow_right"}) {
            out.add(model(m));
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
        Part part = (name, l) -> draw(pose, buffers, state, name, l, overlay, RenderType.cutout());
        Part glass = (name, l) -> draw(pose, buffers, state, name, l, overlay, RenderType.translucent());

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
            case IRIS -> iris(pose, part, id, t, light, type);
            case JAW -> jaw(pose, part, id, t, light, type);
            case VAULT -> vault(door, pose, part, id, t, light, partial, type);
            case CELL -> cell(pose, part, glass, id, t, light, type);
            case AIRLOCK -> airlock(pose, part, id, t, light, type);
            case ELEVATOR -> elevator(door, pose, buffers, part, t, light, type);
        }
        long time = door.getLevel() == null ? 0 : door.getLevel().getGameTime();
        int status = status(door, state, time);
        switch (type) {
            case IRIS -> lamp(pose, buffers, state, 23, 44.5f, 11, 5, status, overlay, light);
            case JAW -> lamp(pose, buffers, state, 15, 30.5f, 11, 5, status, overlay, light);
            case VAULT -> lamp(pose, buffers, state, 23, 44, 13, 3, status, overlay, light);
            case CELL -> lamp(pose, buffers, state, 15, 30, 12, 4, status, overlay, light);
            case AIRLOCK -> {
                // a row of three: red, amber, green; only the one that matches lights up
                lamp(pose, buffers, state, 12, 29.5f, 12, 4, status == RED ? RED : dim(RED), overlay, light);
                lamp(pose, buffers, state, 15, 29.5f, 12, 4, status == AMBER ? AMBER : dim(AMBER), overlay, light);
                lamp(pose, buffers, state, 18, 29.5f, 12, 4, status == GREEN ? GREEN : dim(GREEN), overlay, light);
            }
            default -> { }
        }
        if (block.secure()) {
            // clearance lamp on the right-hand jamb, front and back
            float x = state.getValue(BigDoorBlock.WIDTH) * 16 - 2.5f;
            float y = 18;
            float[] z = switch (type) {
                case BULKHEAD -> new float[]{11, 4};
                case BLAST -> new float[]{13, 3};
                case IRIS -> new float[]{11, 5};
                case JAW -> new float[]{11, 5};
                case VAULT -> new float[]{13, 3};
                case CELL -> new float[]{12, 4};
                case AIRLOCK -> new float[]{12, 4};
                default -> new float[]{10, 6};
            };
            if (type == BigDoorType.IRIS || type == BigDoorType.VAULT) x = 43;
            if (type == BigDoorType.JAW) x = 30;
            if (type == BigDoorType.CELL) {
                x = 25;
                y = 30;
            }
            com.latexoutbreak.client.security.SecurityClient.lockLight(pose, buffers, state,
                    state.getValue(com.latexoutbreak.security.SecureAccess.CLEARANCE), x, y, z[0], z[1], overlay);
        }
        pose.popPose();
    }

    private static void draw(PoseStack pose, MultiBufferSource buffers, BlockState state, String name, int light, int overlay, RenderType type) {
        var models = Minecraft.getInstance().getModelManager();
        Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(type), state,
                models.getModel(model(name)), 1f, 1f, 1f, light, overlay, ModelData.EMPTY, type);
    }

    /** Red when shut, flashing amber while it moves (or an airlock cycles), green once open. */
    private static int status(BigDoorBlockEntity door, BlockState state, long time) {
        if (door.moving() || door.cycling()) return (time / 4) % 2 == 0 ? AMBER : dim(AMBER);
        return state.getValue(BigDoorBlock.OPEN) ? GREEN : RED;
    }

    private static int dim(int color) {
        return (color >> 18 & 63) << 16 | (color >> 10 & 63) << 8 | (color >> 2 & 63);
    }

    /** A status lamp at (x, y) on the door's front face (z = zFront) and back face (z = zBack), in pixels. */
    private static void lamp(PoseStack pose, MultiBufferSource buffers, BlockState state, float x, float y, float zFront, float zBack, int color,
                             int overlay, int light) {
        float r = (color >> 16 & 255) / 255f, g = (color >> 8 & 255) / 255f, b = (color & 255) / 255f;
        boolean lit = (color & 0xC0C0C0) != 0 && Math.max(r, Math.max(g, b)) > 0.5f;
        for (float z : new float[]{zFront, zBack - 0.5f}) {
            pose.pushPose();
            pose.translate(x * PX, y * PX, z * PX);
            com.latexoutbreak.client.security.SecurityClient.draw(pose, buffers, state, com.latexoutbreak.client.security.SecurityClient.LOCK_LIGHT,
                    lit ? LightTexture.FULL_BRIGHT : light, overlay, r, g, b);
            pose.popPose();
        }
    }

    // ---- iris: eight blades, each swinging out about a pivot on the rim ----------------------------------

    /** Pivot of blade 0 (the one pointing up), relative to the door centre, in pixels. Must match gen_doors_more.py. */
    private static final float IRIS_PIVOT_X = -8.03f;
    private static final float IRIS_PIVOT_Y = 17.22f;

    private static void iris(PoseStack pose, Part part, String id, float t, int light, BigDoorType type) {
        float swing = BigDoorBlockEntity.phase(t, BigDoorBlockEntity.IRIS_START, type.duration) * 95f;
        for (int i = 0; i < 8; i++) {
            pose.pushPose();
            pose.translate(1.5, 1.5, i * 0.45f * PX);
            pose.mulPose(Axis.ZP.rotationDegrees(i * 45));
            pose.translate(IRIS_PIVOT_X * PX, IRIS_PIVOT_Y * PX, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(swing));
            pose.translate(-IRIS_PIVOT_X * PX, -IRIS_PIVOT_Y * PX, 0);
            part.draw(id + "_blade", light);
            pose.popPose();
        }
    }

    // ---- jaw: four toothed panels part diagonally ---------------------------------------------------------

    private static void jaw(PoseStack pose, Part part, String id, float t, int light, BigDoorType type) {
        float o = (2 * BigDoorBlockEntity.phase(t, 2, BigDoorBlockEntity.JAW_RELEASE)
                + 14 * BigDoorBlockEntity.phase(t, BigDoorBlockEntity.JAW_RELEASE, type.duration)) * PX;
        at(pose, -o, o, 0, () -> part.draw(id + "_panel_tl", light));
        at(pose, o, o, 0, () -> part.draw(id + "_panel_tr", light));
        at(pose, -o, -o, 0, () -> part.draw(id + "_panel_bl", light));
        at(pose, o, -o, 0, () -> part.draw(id + "_panel_br", light));
    }

    // ---- vault: handle, bolts, push out on the arm, swing aside --------------------------------------------

    private static void vault(BigDoorBlockEntity door, PoseStack pose, Part part, String id, float t, int light, float partial, BigDoorType type) {
        float spin = BigDoorBlockEntity.phase(t, 0, BigDoorBlockEntity.VAULT_SPIN_END) * 540f;
        float bolts = BigDoorBlockEntity.phase(t, BigDoorBlockEntity.VAULT_BOLTS_START, BigDoorBlockEntity.VAULT_BOLTS_END) * 5;
        float push = BigDoorBlockEntity.phase(t, BigDoorBlockEntity.VAULT_PUSH_START, BigDoorBlockEntity.VAULT_PUSH_END) * 10;
        float swing = BigDoorBlockEntity.phase(t, BigDoorBlockEntity.VAULT_PUSH_END, type.duration) * 100f;
        // the telescoping hinge arm reaches out from the frame as the door pushes out
        if (push > 0.01f) {
            pose.pushPose();
            pose.translate(0, 0, 13 * PX);
            pose.scale(1, 1, push);
            pose.translate(0, 0, -13 * PX);
            part.draw("vault_arm", light);
            pose.popPose();
        }
        pose.pushPose();
        // the hinge pin sits at the end of the arm, on the door's front-left edge
        float pz = (13 + push) * PX;
        pose.translate(6 * PX, 0, pz);
        pose.mulPose(Axis.YP.rotationDegrees(-swing));
        pose.translate(-6 * PX, 0, -pz);
        pose.translate(1.5, 1.5, push * PX);
        at(pose, -0.5f, -0.5f, 0, () -> part.draw(id + "_body", light));
        for (int i = 0; i < 8; i++) {
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(i * 45 + 22.5f));
            pose.translate(-bolts * PX, 0, 0);
            part.draw("vault_bolt", light);
            pose.popPose();
        }
        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(-spin));
        part.draw("vault_handle", light);
        pose.popPose();
        pose.popPose();
        // spinning beacons on the top corners while it moves
        boolean moving = door.moving();
        float time = (door.getLevel() == null ? 0 : door.getLevel().getGameTime() % 360) + partial;
        for (float x : new float[]{3 * PX, 3 - 3 * PX}) {
            pose.pushPose();
            pose.translate(x, 44 * PX, 14.5f * PX);
            if (moving) pose.mulPose(Axis.YP.rotationDegrees(time * 24));
            pose.translate(-0.5, 0, -0.5);
            part.draw(moving ? "blast_door_beacon_lit" : "blast_door_beacon", moving ? LightTexture.FULL_BRIGHT : light);
            pose.popPose();
        }
    }

    // ---- containment cell: clamps drop, pistons lift the glass ----------------------------------------------

    private static void cell(PoseStack pose, Part part, Part glass, String id, float t, int light, BigDoorType type) {
        float clamps = BigDoorBlockEntity.phase(t, 0, BigDoorBlockEntity.CELL_CLAMPS) * 4;
        float lift = BigDoorBlockEntity.phase(t, BigDoorBlockEntity.CELL_CLAMPS, type.duration) * 30;
        for (float x : new float[]{7, 23}) at(pose, x * PX, -clamps * PX, 0, () -> part.draw("cell_clamp", light));
        // piston rods: from the top of each cylinder (y 12) up to the panel's lug (y 24 + lift)
        float rod = 12 + lift;
        for (float x : new float[]{0.5f, 29.5f}) {
            pose.pushPose();
            pose.translate(x * PX, 12 * PX, 0);
            pose.scale(1, rod, 1);
            part.draw("cell_rod", light);
            pose.popPose();
        }
        at(pose, 0, lift * PX, 0, () -> glass.draw(id + "_panel", light));
    }

    // ---- airlock: the latches draw back, then the panel slides into the wall --------------------------------

    private static void airlock(PoseStack pose, Part part, String id, float t, int light, BigDoorType type) {
        float latch = BigDoorBlockEntity.phase(t, 0, BigDoorBlockEntity.AIRLOCK_UNSEAL) * 5;
        float slide = BigDoorBlockEntity.phase(t, BigDoorBlockEntity.AIRLOCK_UNSEAL, type.duration) * 30;
        pose.pushPose();
        pose.translate(-slide * PX, 0, 0);
        part.draw(id + "_panel", light);
        for (float y : new float[]{6, 15, 24}) at(pose, -latch * PX, y * PX, 0, () -> part.draw("airlock_latch", light));
        pose.popPose();
    }

    // ---- elevator: two-speed panels part from the middle under the floor display ----------------------------

    private static void elevator(BigDoorBlockEntity door, PoseStack pose, MultiBufferSource buffers, Part part, float t, int light, BigDoorType type) {
        float fast = BigDoorBlockEntity.phase(t, 0, type.duration) * 14;
        float slow = BigDoorBlockEntity.phase(t, BigDoorBlockEntity.ELEVATOR_SLOW, type.duration) * 14;
        at(pose, -fast * PX, 0, 0, () -> part.draw("elevator_door_fast_left", light));
        at(pose, fast * PX, 0, 0, () -> part.draw("elevator_door_fast_right", light));
        at(pose, -slow * PX, 0, 0, () -> part.draw("elevator_door_slow_left", light));
        at(pose, slow * PX, 0, 0, () -> part.draw("elevator_door_slow_right", light));
        // floor display, front and back: an arrow while the doors move, then the floor
        boolean moving = door.moving();
        long time = door.getLevel() == null ? 0 : door.getLevel().getGameTime();
        String arrow = moving && (time / 5) % 2 == 0 ? (door.getBlockState().getValue(BigDoorBlock.OPEN) ? "\u25b2" : "\u25bc") : " ";
        String label = arrow + BigDoorBlockEntity.floorLabel(door.floor());
        var font = Minecraft.getInstance().font;
        for (boolean back : new boolean[]{false, true}) {
            pose.pushPose();
            if (back) {
                pose.translate(1, 0, 0.5);
                pose.mulPose(Axis.YP.rotationDegrees(180));
                pose.translate(-1, 0, -0.5);
            }
            pose.translate(16 * PX, 30.6f * PX, (back ? 11.05f : 11.05f) * PX);
            float s = 3.2f / 9f * PX;
            pose.scale(s, -s, s);
            float w = font.width(label);
            font.drawInBatch(label, -w / 2, 0, 0xFFB030, false, pose.last().pose(), buffers, net.minecraft.client.gui.Font.DisplayMode.POLYGON_OFFSET,
                    0, LightTexture.FULL_BRIGHT);
            pose.popPose();
        }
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
