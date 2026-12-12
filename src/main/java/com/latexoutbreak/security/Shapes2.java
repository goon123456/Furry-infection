package com.latexoutbreak.security;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

/** Rotates shapes drawn facing north to the other horizontal directions (clockwise from above). */
final class Shapes2 {
    static Map<Direction, VoxelShape> horizontal(VoxelShape north) {
        Map<Direction, VoxelShape> map = new EnumMap<>(Direction.class);
        VoxelShape s = north;
        for (Direction d : new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
            map.put(d, s);
            VoxelShape[] acc = {Shapes.empty()};
            s.forAllBoxes((x1, y1, z1, x2, y2, z2) -> acc[0] = Shapes.or(acc[0], Shapes.box(1 - z2, y1, x1, 1 - z1, y2, x2)));
            s = acc[0];
        }
        return map;
    }

    private Shapes2() { }
}
