package com.latexoutbreak.facility;

import com.latexoutbreak.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;

/** Runs a floor hatch's opening sequence: the wheel spins, the latch draws back, the lid swings up. */
public class HatchBlockEntity extends BlockEntity {
    public static final int DURATION = 40;
    public static final int WHEEL_END = 12;
    public static final int LATCH_START = 8;
    public static final int LATCH_END = 14;
    public static final int CLEAR = 30;

    private int ticks;
    private int previous;
    private boolean started;

    public HatchBlockEntity(BlockPos pos, BlockState state) {
        super(FacilityRegistry.HATCH_BE.get(), pos, state);
    }

    private static boolean tickTimeline(HatchBlockEntity hatch, BlockState state) {
        int target = state.getValue(HatchBlock.OPEN) ? DURATION : 0;
        hatch.previous = hatch.ticks;
        if (!hatch.started) {
            hatch.started = true;
            hatch.ticks = hatch.previous = target;
            return false;
        }
        if (hatch.ticks == target) return false;
        hatch.ticks += hatch.ticks < target ? 1 : -1;
        return true;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, HatchBlockEntity hatch) {
        HatchBlock block = (HatchBlock) state.getBlock();
        boolean moving = tickTimeline(hatch, state);
        boolean opening = hatch.ticks > hatch.previous;
        if (moving) hatch.sounds(level, hatch.ticks, opening);
        boolean open = state.getValue(HatchBlock.OPEN);
        boolean clear = open && hatch.ticks >= CLEAR;
        if (clear != state.getValue(HatchBlock.PASSABLE)) block.setPassable(level, pos, state, clear);
        if (!open && hatch.ticks < CLEAR && (moving || level.getGameTime() % 5 == 0)) {
            DoorCrush.apply(level, block.closedBox(pos, state), Direction.UP, moving);
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, HatchBlockEntity hatch) {
        if (!tickTimeline(hatch, state)) return;
        // a puff of dust as the lid lifts off its seat, and again when it slams shut
        if (hatch.ticks == LATCH_END + 1 || hatch.ticks == LATCH_END && hatch.previous > hatch.ticks) {
            double y = pos.getY() + (state.getValue(HatchBlock.HALF) == Half.TOP ? 1.0 : 0.2);
            for (int i = 0; i < 10; i++) {
                double a = level.random.nextDouble() * Math.PI * 2;
                double x = pos.getX() + 0.5 + Math.cos(a) * 0.5;
                double z = pos.getZ() + 0.5 + Math.sin(a) * 0.5;
                level.addParticle(ParticleTypes.POOF, x, y, z, Math.cos(a) * 0.05, 0.02, Math.sin(a) * 0.05);
            }
        }
    }

    private void sounds(Level level, int t, boolean opening) {
        if (t == (opening ? 1 : WHEEL_END - 1)) play(level, ModSounds.DOOR_WHEEL.get(), 0.7f, 1.4f);
        if (t == (opening ? LATCH_START : LATCH_END - 1)) play(level, ModSounds.DOOR_LATCH.get(), 0.9f, 1.1f);
        if (opening ? t == LATCH_END + 1 : t == DURATION - 1) play(level, ModSounds.DOOR_CREAK.get(), 0.6f, 1.5f);
        if (!opening && t == LATCH_END) play(level, ModSounds.DOOR_THUD.get(), 0.6f, 1.5f);
    }

    private void play(Level level, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, volume, pitch);
    }

    public float time(float partial) {
        return Mth.lerp(partial, previous, ticks);
    }
}
