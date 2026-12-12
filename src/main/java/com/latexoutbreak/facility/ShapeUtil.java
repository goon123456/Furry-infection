package com.latexoutbreak.facility;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

/** Rotates shapes drawn facing north to the other horizontal directions. */
final class ShapeUtil {
    static Map<Direction, VoxelShape> horizontal(VoxelShape north) {
        Map<Direction, VoxelShape> map = new EnumMap<>(Direction.class);
        map.put(Direction.NORTH, north);
        map.put(Direction.EAST, rotate(north, 1));
        map.put(Direction.SOUTH, rotate(north, 2));
        map.put(Direction.WEST, rotate(north, 3));
        return map;
    }

    /** Rotates clockwise (seen from above) by quarter turns. */
    static VoxelShape rotate(VoxelShape shape, int quarters) {
        VoxelShape out = shape;
        for (int i = 0; i < quarters; i++) {
            VoxelShape[] acc = {Shapes.empty()};
            out.forAllBoxes((x1, y1, z1, x2, y2, z2) ->
                    acc[0] = Shapes.or(acc[0], Shapes.box(1 - z2, y1, x1, 1 - z1, y2, x2)));
            out = acc[0];
        }
        return out;
    }

    private ShapeUtil() { }
}
