package com.latexoutbreak.power;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * A block that runs on facility power. Link it to a Breaker Box with a Facility Linker and it only works while that
 * breaker is live. Blocks that were never linked always work, so older builds keep running.
 */
public interface PowerConsumer {
    /** Set on blocks that show being without power (dark screens, still fans). */
    BooleanProperty OFFLINE = BooleanProperty.create("offline");

    /** Called when the breaker this block hangs off goes live or dead (and now and then to resync). */
    default void onPowerChanged(Level level, BlockPos pos, BlockState state, boolean powered) {
        if (state.hasProperty(OFFLINE) && state.getValue(OFFLINE) == powered) {
            level.setBlock(pos, state.setValue(OFFLINE, !powered), Block.UPDATE_ALL);
        }
    }
}
