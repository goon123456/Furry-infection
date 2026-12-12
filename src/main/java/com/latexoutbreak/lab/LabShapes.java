package com.latexoutbreak.lab;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Builds block shapes from boxes drawn for a north-facing block (front = low z) and turns them to other facings. */
final class LabShapes {
    static VoxelShape rotated(Direction facing, double[]... boxes) {
        VoxelShape shape = Shapes.empty();
        for (double[] b : boxes) {
            double x1 = b[0], y1 = b[1], z1 = b[2], x2 = b[3], y2 = b[4], z2 = b[5];
            double[] r = switch (facing) {
                case SOUTH -> new double[]{16 - x2, y1, 16 - z2, 16 - x1, y2, 16 - z1};
                case EAST -> new double[]{16 - z2, y1, x1, 16 - z1, y2, x2};
                case WEST -> new double[]{z1, y1, 16 - x2, z2, y2, 16 - x1};
                default -> b;
            };
            shape = Shapes.or(shape, Block.box(r[0], r[1], r[2], r[3], r[4], r[5]));
        }
        return shape.optimize();
    }

    static double[] box(double x1, double y1, double z1, double x2, double y2, double z2) {
        return new double[]{x1, y1, z1, x2, y2, z2};
    }

    private LabShapes() { }
}
