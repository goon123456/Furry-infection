package com.latexoutbreak.security;

import com.latexoutbreak.ModSounds;
import com.latexoutbreak.entity.LatexBeast;
import com.latexoutbreak.facility.BigDoorBlock;
import com.latexoutbreak.facility.BigDoorBlockEntity;
import com.latexoutbreak.facility.FacilityRegistry;
import com.latexoutbreak.facility.LabLightBlock;
import com.latexoutbreak.facility.SlidingDoorBlock;
import com.latexoutbreak.facility.SlidingDoorBlockEntity;
import com.latexoutbreak.infection.Infection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

/** Runs a lockdown alarm: watches for creatures, then wails, flashes and keeps the doors around it shut. */
public class AlarmBlockEntity extends BlockEntity {
    private static final int SENSE = 12;
    private static final int CALM = 200;
    private int quiet;
    /** Held on by a security console in lockdown. */
    private boolean forced;
    private int ticks;
    /** Red lights found when the alarm went off (rescanned every few seconds while it sounds). */
    private List<BlockPos> lights = List.of();

    public AlarmBlockEntity(BlockPos pos, BlockState state) {
        super(SecurityRegistry.ALARM_BE.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AlarmBlockEntity alarm) {
        alarm.ticks++;
        boolean active = state.getValue(AlarmBlock.ACTIVE);
        if (state.getValue(com.latexoutbreak.power.PowerConsumer.OFFLINE)) {
            // no power, no siren
            if (active) {
                alarm.stop(level);
                level.setBlock(pos, state.setValue(AlarmBlock.ACTIVE, false), Block.UPDATE_ALL);
            }
            return;
        }
        if (alarm.ticks % 10 == 0) {
            boolean intruder = alarm.forced || !level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(SENSE),
                    e -> e.isAlive() && (e instanceof LatexBeast || e instanceof Player p && !p.isSpectator() && Infection.isTransformed(p))).isEmpty();
            if (intruder) {
                alarm.quiet = 0;
                if (!active) alarm.start(level, pos, state);
            } else if (active && (alarm.quiet += 10) >= CALM) {
                alarm.stop(level);
                level.setBlock(pos, state.setValue(AlarmBlock.ACTIVE, false), Block.UPDATE_ALL);
                return;
            }
        }
        if (active) {
            if (alarm.ticks % 28 == 0) {
                level.playSound(null, pos, ModSounds.DOOR_ALARM.get(), SoundSource.BLOCKS, 2f, 0.85f);
            }
            if (alarm.ticks % 100 == 0) alarm.scanLights(level);
            if (alarm.ticks % 10 == 0) alarm.flash(level, (alarm.ticks / 10) % 2 == 0);
            // keep re-registering, in case the world was reloaded mid-alarm
            Lockdown.start(level, pos);
        }
    }

    private void start(Level level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state.setValue(AlarmBlock.ACTIVE, true), Block.UPDATE_ALL);
        Lockdown.start(level, pos);
        scanLights(level);
        level.playSound(null, pos, ModSounds.DOOR_ALARM.get(), SoundSource.BLOCKS, 2f, 0.85f);
        // Slam every door in range.
        for (BlockEntity be : nearby(level, pos)) {
            BlockState s = be.getBlockState();
            if (be instanceof SlidingDoorBlockEntity && s.getBlock() instanceof SlidingDoorBlock door && s.getValue(SlidingDoorBlock.OPEN)) {
                door.setOpen(level, s, be.getBlockPos(), false);
            } else if (be instanceof BigDoorBlockEntity && s.getBlock() instanceof BigDoorBlock door && s.getValue(BigDoorBlock.OPEN)) {
                door.setOpen(level, be.getBlockPos(), false);
            } else if (be instanceof com.latexoutbreak.facility.HatchBlockEntity && s.getBlock() instanceof com.latexoutbreak.facility.HatchBlock hatch
                    && hatch.isDoorOpen(s)) {
                hatch.setDoorOpen(level, be.getBlockPos(), false);
            }
        }
    }

    /** A security console holds the alarm on (or lets it go: it calms down at its next check if nobody's around). */
    public void setForced(boolean forced) {
        if (this.forced && !forced) quiet = CALM;
        this.forced = forced;
    }

    void stop(Level level) {
        Lockdown.stop(level, worldPosition);
        flash(level, true);
        // Lights go back to what redstone says.
        forRedLights(level, (p, s) -> {
            boolean lit = !level.hasNeighborSignal(p) && com.latexoutbreak.power.Power.isPowered(level, p);
            if (s.getValue(LabLightBlock.LIT) != lit) level.setBlock(p, s.setValue(LabLightBlock.LIT, lit), Block.UPDATE_CLIENTS);
        });
    }

    private void flash(Level level, boolean on) {
        forRedLights(level, (p, s) -> {
            if (!com.latexoutbreak.power.Power.isPowered(level, p)) return;
            if (s.getValue(LabLightBlock.LIT) != on) level.setBlock(p, s.setValue(LabLightBlock.LIT, on), Block.UPDATE_CLIENTS);
        });
    }

    private void scanLights(Level level) {
        Block red = FacilityRegistry.LAB_LIGHT_RED.get();
        int r = Lockdown.RANGE;
        List<BlockPos> found = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(worldPosition.offset(-r, -6, -r), worldPosition.offset(r, 6, r))) {
            if (level.getBlockState(p).is(red)) found.add(p.immutable());
        }
        lights = found;
    }

    private void forRedLights(Level level, java.util.function.BiConsumer<BlockPos, BlockState> action) {
        Block red = FacilityRegistry.LAB_LIGHT_RED.get();
        for (BlockPos p : lights) {
            BlockState s = level.getBlockState(p);
            if (s.is(red)) action.accept(p, s);
        }
    }

    private static List<BlockEntity> nearby(Level level, BlockPos pos) {
        List<BlockEntity> out = new ArrayList<>();
        int r = Lockdown.RANGE;
        for (int cx = SectionPos.blockToSectionCoord(pos.getX() - r); cx <= SectionPos.blockToSectionCoord(pos.getX() + r); cx++) {
            for (int cz = SectionPos.blockToSectionCoord(pos.getZ() - r); cz <= SectionPos.blockToSectionCoord(pos.getZ() + r); cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                LevelChunk chunk = level.getChunk(cx, cz);
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    BlockPos p = be.getBlockPos();
                    if (Math.abs(p.getX() - pos.getX()) <= r && Math.abs(p.getY() - pos.getY()) <= r && Math.abs(p.getZ() - pos.getZ()) <= r) out.add(be);
                }
            }
        }
        return out;
    }
}
