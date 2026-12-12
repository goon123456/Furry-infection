package com.latexoutbreak.security;

import com.latexoutbreak.power.Links;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Tracks what's locked down. Doors within {@link #RANGE} blocks of a sounding alarm stay shut until it goes quiet, and
 * every block linked to a Security Console in lockdown stays locked until the console lifts it.
 */
public final class Lockdown {
    public static final int RANGE = 16;
    private static final Map<ResourceKey<Level>, Set<BlockPos>> ALARMS = new HashMap<>();
    private static final Map<ResourceKey<Level>, Map<BlockPos, Set<BlockPos>>> CONSOLES = new HashMap<>();

    static void start(Level level, BlockPos alarm) {
        ALARMS.computeIfAbsent(level.dimension(), k -> new HashSet<>()).add(alarm.immutable());
    }

    static void stop(Level level, BlockPos alarm) {
        Set<BlockPos> set = ALARMS.get(level.dimension());
        if (set != null) set.remove(alarm);
    }

    static void lockLinked(Level level, BlockPos console, Set<BlockPos> linked) {
        CONSOLES.computeIfAbsent(level.dimension(), k -> new HashMap<>()).put(console.immutable(), Set.copyOf(linked));
    }

    static void unlockLinked(Level level, BlockPos console) {
        Map<BlockPos, Set<BlockPos>> map = CONSOLES.get(level.dimension());
        if (map != null) map.remove(console);
    }

    /** True if an alarm or a console has the block at {@code pos} locked. Server side only. */
    public static boolean isLocked(Level level, BlockPos pos) {
        if (level.isClientSide) return false;
        Set<BlockPos> set = ALARMS.get(level.dimension());
        if (set != null) {
            for (BlockPos a : set) {
                if (Math.abs(a.getX() - pos.getX()) <= RANGE && Math.abs(a.getY() - pos.getY()) <= RANGE
                        && Math.abs(a.getZ() - pos.getZ()) <= RANGE) return true;
            }
        }
        Map<BlockPos, Set<BlockPos>> consoles = CONSOLES.get(level.dimension());
        if (consoles != null && !consoles.isEmpty()) {
            BlockPos base = Links.normalize(level, pos);
            for (Set<BlockPos> linked : consoles.values()) if (linked.contains(base)) return true;
        }
        return false;
    }

    private Lockdown() { }
}
