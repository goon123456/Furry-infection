package com.latexoutbreak.facility;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Remembers how far a sliding door's panels have slid, so the renderer can animate them. Client only. */
public class SlidingDoorBlockEntity extends BlockEntity {
    private static final float SPEED = 0.16f;
    private float progress;
    private float previous;
    private boolean started;

    public SlidingDoorBlockEntity(BlockPos pos, BlockState state) {
        super(FacilityRegistry.SLIDING_DOOR_BE.get(), pos, state);
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, SlidingDoorBlockEntity door) {
        float target = state.getValue(SlidingDoorBlock.OPEN) ? 1f : 0f;
        if (!door.started) {
            // Doors that load in already open don't slide open in front of you.
            door.started = true;
            door.progress = door.previous = target;
            return;
        }
        door.previous = door.progress;
        door.progress = Mth.approach(door.progress, target, SPEED);
    }

    /** 0 closed .. 1 open, eased. */
    public float openAmount(float partial) {
        float t = Mth.lerp(partial, previous, progress);
        return t * t * (3 - 2 * t);
    }
}
