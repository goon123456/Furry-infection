package com.latexoutbreak.gas;

import com.latexoutbreak.block.ModBlocks;
import com.latexoutbreak.infection.Strain;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import com.mojang.serialization.MapCodec;

/** A cracked storage vat of goo. It vents gas often and now and then drips a puddle of goo next to it. */
public class CrackedTankBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<CrackedTankBlock> CODEC = simpleCodec(CrackedTankBlock::new);
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 16, 15);

    public CrackedTankBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!level.isClientSide) level.scheduleTick(pos, this, 40);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.scheduleTick(pos, this, 80 + random.nextInt(60));
        if (level.hasNeighborSignal(pos)) return;
        GooPipeBlock.leak(level, pos, Strain.DARK, 2f, random);
        if (random.nextInt(6) == 0) {
            BlockPos drip = pos.relative(state.getValue(FACING));
            BlockState puddle = ModBlocks.puddleFor(Strain.DARK).defaultBlockState();
            if (level.getBlockState(drip).isAir() && puddle.canSurvive(level, drip)) level.setBlockAndUpdate(drip, puddle);
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        Direction f = state.getValue(FACING);
        if (random.nextInt(2) == 0) {
            level.addParticle(ParticleTypes.DRIPPING_OBSIDIAN_TEAR, pos.getX() + 0.5 + f.getStepX() * 0.45, pos.getY() + 0.3 + random.nextDouble() * 0.4,
                    pos.getZ() + 0.5 + f.getStepZ() * 0.45, 0, 0, 0);
        }
    }
}
