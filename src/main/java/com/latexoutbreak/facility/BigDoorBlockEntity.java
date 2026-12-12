package com.latexoutbreak.facility;

import com.latexoutbreak.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Runs a big door's opening sequence. Both sides count ticks along the same timeline: the server plays the sounds and
 * decides when the doorway is clear, the client animates the moving parts from it. Closing plays the timeline in
 * reverse.
 */
public class BigDoorBlockEntity extends BlockEntity {
    /** Bulkhead timeline: the wheel spins, then the bolts pull in, then the hatch swings. */
    public static final int WHEEL_END = 16;
    public static final int BOLTS_START = 12;
    public static final int BOLTS_END = 20;
    /** Blast doors flash and wail for this long before they start to move. */
    public static final int BLAST_WARNING = 16;

    private int ticks;
    private int previous;
    private boolean started;

    public BigDoorBlockEntity(BlockPos pos, BlockState state) {
        super(FacilityRegistry.BIG_DOOR_BE.get(), pos, state);
    }

    public BigDoorType type() {
        return ((BigDoorBlock) getBlockState().getBlock()).type();
    }

    private static boolean tickTimeline(BigDoorBlockEntity door, BlockState state) {
        BigDoorType type = ((BigDoorBlock) state.getBlock()).type();
        int target = state.getValue(BigDoorBlock.OPEN) ? type.duration : 0;
        door.previous = door.ticks;
        if (!door.started) {
            // Doors that load in already open don't replay the whole sequence.
            door.started = true;
            door.ticks = door.previous = target;
            return false;
        }
        if (door.ticks == target) return false;
        door.ticks += door.ticks < target ? 1 : -1;
        return true;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, BigDoorBlockEntity door) {
        BigDoorBlock block = (BigDoorBlock) state.getBlock();
        BigDoorType type = block.type();
        boolean moving = tickTimeline(door, state);
        boolean opening = door.ticks > door.previous;
        if (moving) door.sounds(level, type, door.ticks, opening);
        boolean clear = state.getValue(BigDoorBlock.OPEN) && door.ticks >= type.duration * 3 / 4;
        if (clear != state.getValue(BigDoorBlock.PASSABLE)) block.setPassable(level, pos, clear);
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, BigDoorBlockEntity door) {
        if (!tickTimeline(door, state) || door.type() != BigDoorType.BULKHEAD) return;
        // Steam bursts out of the seal as the bolts let go (and again as it locks).
        if (door.ticks >= BOLTS_END - 2 && door.ticks <= BOLTS_END + 6) {
            Direction facing = state.getValue(BigDoorBlock.FACING);
            Direction right = BigDoorBlock.right(facing);
            Direction front = facing.getOpposite();
            for (int i = 0; i < 6; i++) {
                double a = level.random.nextDouble() * Math.PI * 2;
                double cx = 1 + Math.cos(a) * 0.9;
                double cy = 1 + Math.sin(a) * 0.9;
                double x = pos.getX() + 0.5 + right.getStepX() * (cx - 0.5) + front.getStepX() * 0.45;
                double y = pos.getY() + cy;
                double z = pos.getZ() + 0.5 + right.getStepZ() * (cx - 0.5) + front.getStepZ() * 0.45;
                double speed = 0.05 + level.random.nextDouble() * 0.06;
                level.addParticle(ParticleTypes.CLOUD, x, y, z,
                        front.getStepX() * speed + Math.cos(a) * right.getStepX() * 0.03, Math.sin(a) * 0.03 + 0.01,
                        front.getStepZ() * speed + Math.cos(a) * right.getStepZ() * 0.03);
            }
        }
    }

    private void sounds(Level level, BigDoorType type, int t, boolean opening) {
        int d = type.duration;
        switch (type) {
            case DOUBLE -> {
                if (opening ? t == 1 : t == d - 1) play(level, ModSounds.DOOR_SLIDE.get(), 1f, opening ? 1f : 0.9f);
            }
            case BULKHEAD -> {
                if (t == (opening ? 1 : WHEEL_END - 1)) play(level, ModSounds.DOOR_WHEEL.get(), 1f, 1f);
                if (t == (opening ? BOLTS_START : BOLTS_END)) play(level, ModSounds.DOOR_BOLTS.get(), 1f, opening ? 1f : 0.9f);
                if (opening && t == BOLTS_END - 2) play(level, ModSounds.DOOR_HISS.get(), 1f, 1f);
                if (!opening && t == 4) play(level, ModSounds.DOOR_HISS.get(), 0.7f, 1.3f);
                if (opening ? t == BOLTS_END + 1 : t == d - 1) play(level, SoundEvents.IRON_DOOR_OPEN, 1f, 0.5f);
                if (!opening && t == BOLTS_END + 1) play(level, ModSounds.DOOR_THUD.get(), 1f, 1.2f);
            }
            case BLAST -> {
                if ((d - t) % 28 == 1 || t % 28 == 1) play(level, ModSounds.DOOR_ALARM.get(), 1.4f, 1f);
                if (t > BLAST_WARNING && (t - BLAST_WARNING) % 40 == 1) play(level, ModSounds.DOOR_GRIND.get(), 1.5f, 0.9f);
                if (!opening && t == BLAST_WARNING) play(level, ModSounds.DOOR_THUD.get(), 2f, 0.7f);
            }
            case SHUTTER -> {
                if ((opening ? t - 1 : d - 1 - t) % 20 == 0) play(level, ModSounds.DOOR_RATTLE.get(), 1f, opening ? 1f : 0.9f);
                if (!opening && t == 0) play(level, ModSounds.DOOR_THUD.get(), 0.7f, 1.5f);
            }
        }
    }

    private void play(Level level, SoundEvent sound, float volume, float pitch) {
        BlockState state = getBlockState();
        BigDoorType type = ((BigDoorBlock) state.getBlock()).type();
        Direction right = BigDoorBlock.right(state.getValue(BigDoorBlock.FACING));
        float half = (state.getValue(BigDoorBlock.WIDTH) - 1) / 2f;
        double x = worldPosition.getX() + 0.5 + right.getStepX() * half;
        double y = worldPosition.getY() + type.height / 2.0;
        double z = worldPosition.getZ() + 0.5 + right.getStepZ() * half;
        level.playSound(null, x, y, z, sound, SoundSource.BLOCKS, volume, pitch);
    }

    /** Ticks into the opening sequence, between frames. */
    public float time(float partial) {
        return Mth.lerp(partial, previous, ticks);
    }

    /** True while the door is opening or closing. */
    public boolean moving() {
        return ticks != previous || ticks != (getBlockState().getValue(BigDoorBlock.OPEN) ? type().duration : 0);
    }

    /** Eases 0..1 over the part of the timeline from {@code start} to {@code end}. */
    public static float phase(float time, float start, float end) {
        float t = Mth.clamp((time - start) / (end - start), 0f, 1f);
        return t * t * (3 - 2 * t);
    }
}
