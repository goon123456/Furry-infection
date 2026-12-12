package com.latexoutbreak.worldgen;

import com.latexoutbreak.block.GooCrystalBlock;
import com.latexoutbreak.block.ModBlocks;
import com.latexoutbreak.infection.Strain;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * A goo nest in a cave: a cluster of glowing crystals on the floor, walls and ceiling, with puddles of goo between
 * them. Deep nests are mostly dark goo, shallower ones mostly white.
 */
public class GooNestFeature extends Feature<NoneFeatureConfiguration> {
    public GooNestFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        RandomSource random = ctx.random();
        BlockPos pos = ctx.origin();
        if (!level.getBlockState(pos).isAir()) return false;
        // Drop to the cave floor.
        int drop = 0;
        while (level.getBlockState(pos.below()).isAir() && drop++ < 12) pos = pos.below();
        if (!level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) return false;
        // Underground only. (Light isn't worked out yet while features generate, so use the terrain height.)
        if (pos.getY() > level.getHeight(Heightmap.Types.OCEAN_FLOOR, pos.getX(), pos.getZ()) - 4) return false;

        Strain strain = pos.getY() < 0 ? (random.nextInt(4) == 0 ? Strain.WHITE : Strain.DARK)
                : (random.nextInt(4) == 0 ? Strain.DARK : Strain.WHITE);
        GooCrystalBlock crystal = ModBlocks.crystalFor(strain);
        Block puddle = ModBlocks.puddleFor(strain);

        int wanted = 4 + random.nextInt(5), placed = 0;
        for (int i = 0; i < 96 && placed < wanted; i++) {
            BlockPos p = pos.offset(random.nextInt(9) - 4, random.nextInt(6) - 1, random.nextInt(9) - 4);
            if (!level.getBlockState(p).isAir()) continue;
            Direction facing = Direction.getRandom(random);
            BlockPos support = p.relative(facing.getOpposite());
            if (!level.getBlockState(support).isFaceSturdy(level, support, facing)) continue;
            BlockState state = crystal.defaultBlockState().setValue(GooCrystalBlock.FACING, facing)
                    .setValue(GooCrystalBlock.AGE, random.nextInt(4));
            level.setBlock(p, state, Block.UPDATE_CLIENTS);
            placed++;
        }
        for (int i = 0; i < 12; i++) {
            BlockPos p = pos.offset(random.nextInt(7) - 3, random.nextInt(3) - 1, random.nextInt(7) - 3);
            BlockState state = puddle.defaultBlockState();
            if (level.getBlockState(p).isAir() && state.canSurvive(level, p)) level.setBlock(p, state, Block.UPDATE_CLIENTS);
        }
        return placed > 0;
    }
}
