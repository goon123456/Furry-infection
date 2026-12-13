package com.latexoutbreak.power;

import com.latexoutbreak.facility.BigDoorBlock;
import com.latexoutbreak.facility.SlidingDoorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;

/** Helpers shared by everything that links blocks together. */
public final class Links {
    /** Doors take up several blocks: links always point at a door's bottom (bottom-left) block. */
    public static BlockPos normalize(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (s.getBlock() instanceof SlidingDoorBlock && s.getValue(SlidingDoorBlock.HALF) == DoubleBlockHalf.UPPER) return pos.below();
        if (s.getBlock() instanceof BigDoorBlock) return BigDoorBlock.origin(pos, s);
        if (s.getBlock() instanceof com.latexoutbreak.facility.LinkableDoor door) return door.base(pos, s);
        if (s.getBlock() instanceof com.latexoutbreak.facility.RevolvingDoorBlock) return com.latexoutbreak.facility.RevolvingDoorBlock.origin(pos, s);
        return pos.immutable();
    }

    public static @Nullable LinkHub hubAt(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof LinkHub hub ? hub : null;
    }

    public static long[] pack(Collection<BlockPos> list) {
        return list.stream().mapToLong(BlockPos::asLong).toArray();
    }

    private Links() { }
}
