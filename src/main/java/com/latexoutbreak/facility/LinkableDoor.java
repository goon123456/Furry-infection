package com.latexoutbreak.facility;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Doors (other than the sliding and big doors) that a Security Console, alarm or creature can open and shut. */
public interface LinkableDoor {
    /** The block links point at (the door's main block). */
    BlockPos base(BlockPos pos, BlockState state);

    void setDoorOpen(Level level, BlockPos pos, boolean open);

    boolean isDoorOpen(BlockState state);

    default boolean isSecure() { return false; }
}
