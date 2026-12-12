package com.latexoutbreak.power;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** A block entity that the Facility Linker can attach other blocks to (security console, breaker box, generator). */
public interface LinkHub {
    enum Result { LINKED, UNLINKED, FULL }

    /** Can {@code state} at {@code target} (already normalised, see {@link Links#normalize}) be linked to this hub? */
    boolean accepts(Level level, BlockPos target, BlockState state);

    Result toggle(Level level, BlockPos target);

    int linkCount();

    /** What this hub links to, for "can't link" messages ("doors, alarms and other devices"). */
    Component linksWhat();
}
