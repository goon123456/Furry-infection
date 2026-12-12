package com.latexoutbreak.power;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Per-dimension record of which breaker each powered device hangs off, and which breakers are live. */
public class PowerGrid extends SavedData {
    private static final String NAME = "latexoutbreak_power";
    private final Map<BlockPos, BlockPos> devices = new HashMap<>();
    private final Map<BlockPos, Set<BlockPos>> byBreaker = new HashMap<>();
    private final Map<BlockPos, Boolean> live = new HashMap<>();

    public static PowerGrid get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new Factory<>(PowerGrid::new, PowerGrid::load, null), NAME);
    }

    /** True if the device works: it isn't on the grid, or its breaker is live. */
    public boolean isLive(BlockPos device) {
        BlockPos breaker = devices.get(device);
        return breaker == null || live.getOrDefault(breaker, false);
    }

    public BlockPos breakerOf(BlockPos device) { return devices.get(device); }

    public Set<BlockPos> devicesOf(BlockPos breaker) {
        return byBreaker.getOrDefault(breaker, Set.of());
    }

    public void link(BlockPos device, BlockPos breaker) {
        unlink(device);
        devices.put(device, breaker);
        byBreaker.computeIfAbsent(breaker, k -> new LinkedHashSet<>()).add(device);
        setDirty();
    }

    public void unlink(BlockPos device) {
        BlockPos old = devices.remove(device);
        if (old != null) {
            Set<BlockPos> set = byBreaker.get(old);
            if (set != null) set.remove(device);
            setDirty();
        }
    }

    public void setLive(BlockPos breaker, boolean on) {
        Boolean old = live.put(breaker, on);
        if (old == null || old != on) setDirty();
    }

    public boolean breakerLive(BlockPos breaker) { return live.getOrDefault(breaker, false); }

    /** Forgets a breaker; returns the devices that hung off it. */
    public Set<BlockPos> removeBreaker(BlockPos breaker) {
        Set<BlockPos> set = byBreaker.remove(breaker);
        live.remove(breaker);
        if (set == null) return Set.of();
        set.forEach(devices::remove);
        setDirty();
        return set;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        devices.forEach((d, b) -> {
            CompoundTag e = new CompoundTag();
            e.putLong("D", d.asLong());
            e.putLong("B", b.asLong());
            list.add(e);
        });
        tag.put("Devices", list);
        ListTag on = new ListTag();
        live.forEach((b, v) -> {
            CompoundTag e = new CompoundTag();
            e.putLong("B", b.asLong());
            e.putBoolean("Live", v);
            on.add(e);
        });
        tag.put("Breakers", on);
        return tag;
    }

    private static PowerGrid load(CompoundTag tag, HolderLookup.Provider registries) {
        PowerGrid grid = new PowerGrid();
        for (Tag t : tag.getList("Devices", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            grid.link(BlockPos.of(e.getLong("D")), BlockPos.of(e.getLong("B")));
        }
        for (Tag t : tag.getList("Breakers", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            grid.live.put(BlockPos.of(e.getLong("B")), e.getBoolean("Live"));
        }
        return grid;
    }
}
