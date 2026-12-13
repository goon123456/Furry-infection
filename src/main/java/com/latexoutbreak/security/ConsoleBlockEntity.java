package com.latexoutbreak.security;

import com.latexoutbreak.ModSounds;
import com.latexoutbreak.entity.LatexBeast;
import com.latexoutbreak.facility.BigDoorBlock;
import com.latexoutbreak.facility.LabLightBlock;
import com.latexoutbreak.facility.SlidingDoorBlock;
import com.latexoutbreak.infection.Infection;
import com.latexoutbreak.network.ConsoleStatusPayload.Entry;
import com.latexoutbreak.power.BreakerBlock;
import com.latexoutbreak.power.EmergencyLightBlock;
import com.latexoutbreak.power.GeneratorBlock;
import com.latexoutbreak.power.GeneratorBlockEntity;
import com.latexoutbreak.power.LinkHub;
import com.latexoutbreak.power.Links;
import com.latexoutbreak.power.Power;
import com.latexoutbreak.power.PowerConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** The console's links and its mode. A lockdown or evacuation is re-applied every second, so it survives reloads. */
public class ConsoleBlockEntity extends BlockEntity implements LinkHub {
    public enum Mode implements net.minecraft.util.StringRepresentable {
        NORMAL, LOCKDOWN, EVACUATE;

        @Override
        public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    public static final int MAX_LINKS = 64;
    private static final int GREEN = 0x5ce08a, RED = 0xff5a50, AMBER = 0xffb02e, GREY = 0x9aa2ad;

    private final Set<BlockPos> linked = new LinkedHashSet<>();
    private Mode mode = Mode.NORMAL;
    private int ticks;

    public ConsoleBlockEntity(BlockPos pos, BlockState state) {
        super(SecurityRegistry.CONSOLE_BE.get(), pos, state);
    }

    public Mode mode() { return mode; }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ConsoleBlockEntity console) {
        if (++console.ticks % 20 != 0) return;
        if (console.ticks % 100 == 0) console.prune(level);
        switch (console.mode) {
            case LOCKDOWN -> {
                Lockdown.lockLinked(level, pos, console.linked);
                console.forceAlarms(level, true);
            }
            case EVACUATE -> console.setDoors(level, true, false);
            default -> { }
        }
    }

    public void setMode(Level level, Mode next) {
        Mode old = mode;
        mode = next;
        setChanged();
        BlockState here = level.getBlockState(worldPosition);
        if (here.hasProperty(ConsoleBlock.MODE)) level.setBlock(worldPosition, here.setValue(ConsoleBlock.MODE, next), Block.UPDATE_CLIENTS);
        switch (next) {
            case LOCKDOWN -> {
                Lockdown.lockLinked(level, worldPosition, linked);
                setDoors(level, false, false);
                forceAlarms(level, true);
                level.playSound(null, worldPosition, ModSounds.DOOR_ALARM.get(), SoundSource.BLOCKS, 1.5f, 0.7f);
            }
            case EVACUATE -> {
                Lockdown.unlockLinked(level, worldPosition);
                forceAlarms(level, false);
                setDoors(level, true, false);
                level.playSound(null, worldPosition, ModSounds.DOOR_ALARM.get(), SoundSource.BLOCKS, 1.5f, 1.2f);
            }
            case NORMAL -> {
                Lockdown.unlockLinked(level, worldPosition);
                forceAlarms(level, false);
                // after an evacuation, secure doors go back to needing a card
                if (old == Mode.EVACUATE) setDoors(level, false, true);
                level.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 1f, 1.4f);
            }
        }
    }

    /** The console was broken: lift everything it was holding. */
    void release(Level level) {
        Lockdown.unlockLinked(level, worldPosition);
        forceAlarms(level, false);
    }

    private void setDoors(Level level, boolean open, boolean secureOnly) {
        for (BlockPos p : linked) {
            if (!level.isLoaded(p) || !Power.isPowered(level, p)) continue;
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof SlidingDoorBlock door && (!secureOnly || door.needsKeycard())) door.setOpen(level, s, p, open);
            else if (s.getBlock() instanceof BigDoorBlock door && (!secureOnly || door.secure())) door.setOpen(level, p, open);
            else if (s.getBlock() instanceof com.latexoutbreak.facility.LinkableDoor door && (!secureOnly || door.isSecure())) door.setDoorOpen(level, p, open);
        }
    }

    private void forceAlarms(Level level, boolean on) {
        for (BlockPos p : linked) {
            if (level.isLoaded(p) && level.getBlockEntity(p) instanceof AlarmBlockEntity alarm) alarm.setForced(on);
        }
    }

    private void prune(Level level) {
        if (linked.removeIf(p -> level.isLoaded(p) && !accepts(level, p, level.getBlockState(p)))) setChanged();
    }

    // ---- status screen --------------------------------------------------------------------------

    List<Entry> status(ServerLevel level) {
        List<Entry> out = new ArrayList<>();
        for (BlockPos p : linked) {
            if (!level.isLoaded(p)) {
                out.add(new Entry("status.latexoutbreak.device", p, "status.latexoutbreak.no_signal", "", GREY));
                continue;
            }
            BlockState s = level.getBlockState(p);
            Block b = s.getBlock();
            String name = b.getDescriptionId();
            if (b instanceof PowerConsumer && !Power.isPowered(level, p)) {
                out.add(new Entry(name, p, "status.latexoutbreak.no_power", "", RED));
            } else if (b instanceof SlidingDoorBlock || b instanceof BigDoorBlock || b instanceof com.latexoutbreak.facility.LinkableDoor) {
                boolean open = s.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN);
                if (open) out.add(new Entry(name, p, "status.latexoutbreak.open", "", GREEN));
                else if (Lockdown.isLocked(level, p)) out.add(new Entry(name, p, "status.latexoutbreak.locked", "", RED));
                else out.add(new Entry(name, p, "status.latexoutbreak.closed", "", GREY));
            } else if (b instanceof AlarmBlock) {
                boolean on = s.getValue(AlarmBlock.ACTIVE);
                out.add(new Entry(name, p, on ? "status.latexoutbreak.sounding" : "status.latexoutbreak.quiet", "", on ? RED : GREY));
            } else if (b instanceof CameraBlock) {
                int n = level.getEntitiesOfClass(LivingEntity.class, new AABB(p).inflate(12), e -> e.isAlive()
                        && (e instanceof LatexBeast || e instanceof Player pl && !pl.isSpectator() && Infection.isTransformed(pl))).size();
                out.add(n > 0 ? new Entry(name, p, "status.latexoutbreak.intruders", String.valueOf(n), RED)
                        : new Entry(name, p, "status.latexoutbreak.clear", "", GREEN));
            } else if (b instanceof BreakerBlock) {
                if (!s.getValue(BreakerBlock.ON)) out.add(new Entry(name, p, "status.latexoutbreak.off", "", GREY));
                else if (s.getValue(BreakerBlock.POWERED)) out.add(new Entry(name, p, "status.latexoutbreak.live", "", GREEN));
                else out.add(new Entry(name, p, "status.latexoutbreak.dead", "", RED));
            } else if (b instanceof GeneratorBlock && level.getBlockEntity(p) instanceof GeneratorBlockEntity gen) {
                out.add(generatorEntry(name, p, s, gen));
            } else if (b instanceof LabLightBlock || b instanceof EmergencyLightBlock) {
                boolean lit = s.getValue(LabLightBlock.LIT);
                out.add(new Entry(name, p, lit ? "status.latexoutbreak.on" : "status.latexoutbreak.off", "", lit ? GREEN : GREY));
            } else if (Lockdown.isLocked(level, p)) {
                out.add(new Entry(name, p, "status.latexoutbreak.locked", "", RED));
            } else {
                out.add(new Entry(name, p, "status.latexoutbreak.online", "", GREEN));
            }
        }
        return out;
    }

    private static Entry generatorEntry(String name, BlockPos p, BlockState s, GeneratorBlockEntity gen) {
        if (gen.isBroken()) return new Entry(name, p, "status.latexoutbreak.broken", "", RED);
        if (!gen.isOn()) return new Entry(name, p, "status.latexoutbreak.off", "", GREY);
        if (gen.isBackup()) {
            boolean running = s.getValue(GeneratorBlock.RUNNING);
            return new Entry(name, p, running ? "status.latexoutbreak.backup_running" : "status.latexoutbreak.standby",
                    String.valueOf(gen.batteryPercent()), running ? AMBER : GREEN);
        }
        if (!gen.hasFuel()) return new Entry(name, p, "status.latexoutbreak.no_fuel", "", RED);
        return new Entry(name, p, "status.latexoutbreak.fuel", String.valueOf(gen.fuelPercent()), gen.fuelPercent() < 15 ? AMBER : GREEN);
    }

    // ---- linking --------------------------------------------------------------------------------

    @Override
    public boolean accepts(Level level, BlockPos target, BlockState state) {
        Block b = state.getBlock();
        return !target.equals(worldPosition) && !(b instanceof ConsoleBlock)
                && (b instanceof PowerConsumer || b instanceof BreakerBlock || b instanceof GeneratorBlock);
    }

    @Override
    public Result toggle(Level level, BlockPos target) {
        Result r;
        if (linked.remove(target)) {
            r = Result.UNLINKED;
            if (level.getBlockEntity(target) instanceof AlarmBlockEntity alarm) alarm.setForced(false);
        } else if (linked.size() >= MAX_LINKS) {
            return Result.FULL;
        } else {
            linked.add(target.immutable());
            r = Result.LINKED;
        }
        setChanged();
        if (mode == Mode.LOCKDOWN) Lockdown.lockLinked(level, worldPosition, linked);
        return r;
    }

    @Override public int linkCount() { return linked.size(); }

    @Override
    public Component linksWhat() { return Component.translatable("linker.latexoutbreak.console_links"); }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLongArray("Linked", Links.pack(linked));
        tag.putInt("Mode", mode.ordinal());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        linked.clear();
        for (long l : tag.getLongArray("Linked")) linked.add(BlockPos.of(l));
        int m = tag.getInt("Mode");
        mode = m >= 0 && m < Mode.values().length ? Mode.values()[m] : Mode.NORMAL;
    }
}
