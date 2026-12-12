package com.latexoutbreak.facility;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** A lab block overrun by goo: sticky to walk on, and it drips from the bottom. Purely a building block. */
public class GooCoveredBlock extends Block {
    private final ParticleOptions drip;

    public GooCoveredBlock(ParticleOptions drip, Properties properties) {
        super(properties);
        this.drip = drip;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(8) != 0) return;
        BlockPos below = pos.below();
        if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) {
            level.addParticle(drip, pos.getX() + random.nextDouble(), pos.getY() - 0.05, pos.getZ() + random.nextDouble(), 0, 0, 0);
        }
    }
}
