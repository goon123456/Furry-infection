package com.latexoutbreak.security;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Tracks sounding lockdown alarms. Doors within {@link #RANGE} blocks of one stay shut until it goes quiet. */
public final class Lockdown {
    public static final int RANGE = 16;
    private static final Map<ResourceKey<Level>, Set<BlockPos>> ACTIVE = new HashMap<>();

    static void start(Level level, BlockPos alarm) {
        ACTIVE.computeIfAbsent(level.dimension(), k -> new HashSet<>()).add(alarm.immutable());
    }

    static void stop(Level level, BlockPos alarm) {
        Set<BlockPos> set = ACTIVE.get(level.dimension());
        if (set != null) set.remove(alarm);
    }

    /** True if a sounding alarm is close enough to lock the door at {@code pos}. Server side only. */
    public static boolean isLocked(Level level, BlockPos pos) {
        if (level.isClientSide) return false;
        Set<BlockPos> set = ACTIVE.get(level.dimension());
        if (set == null || set.isEmpty()) return false;
        for (BlockPos a : set) {
            if (Math.abs(a.getX() - pos.getX()) <= RANGE && Math.abs(a.getY() - pos.getY()) <= RANGE
                    && Math.abs(a.getZ() - pos.getZ()) <= RANGE) return true;
        }
        return false;
    }

    private Lockdown() { }
}
