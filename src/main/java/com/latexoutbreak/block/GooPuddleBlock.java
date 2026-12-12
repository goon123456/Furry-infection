package com.latexoutbreak.block;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.entity.LatexBeast;
import com.latexoutbreak.infection.Infection;
import com.latexoutbreak.infection.Strain;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import net.minecraft.world.WorldView;

/** A thin, sticky puddle of latex. Slows and infects anything that walks through it, and slowly spreads. */
public class GooPuddleBlock extends Block {
    private static final VoxelShape SHAPE = Block.createCuboidShape(0, 0, 0, 16, 1, 16);
    private final Strain strain;

    public GooPuddleBlock(Strain strain, Settings settings) {
        super(settings);
        this.strain = strain;
    }

    public Strain strain() { return strain; }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return SHAPE;
    }

    @Override
    protected boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) {
        BlockPos below = pos.down();
        return world.getBlockState(below).isSideSolidFullSquare(world, below, Direction.UP);
    }

    @Override
    protected BlockState getStateForNeighborUpdate(BlockState state, Direction direction, BlockState neighborState,
                                                   WorldAccess world, BlockPos pos, BlockPos neighborPos) {
        return canPlaceAt(state, world, pos) ? state : net.minecraft.block.Blocks.AIR.getDefaultState();
    }

    @Override
    protected void onEntityCollision(BlockState state, World world, BlockPos pos, Entity entity) {
        if (!(entity instanceof LivingEntity) || entity instanceof LatexBeast) return;
        if (entity instanceof ServerPlayerEntity player) {
            if (Infection.isTransformed(player) && Infection.get(player).strain() == strain) return; // home sweet goo
            if (world.getTime() % 20 == 0) Infection.infect(player, strain, 3);
        }
        entity.slowMovement(state, new Vec3d(0.7, 1.0, 0.7));
    }

    @Override
    protected void randomTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
        if (!world.getGameRules().getBoolean(LatexOutbreak.DO_GOO_SPREAD) || random.nextInt(4) != 0) return;
        // Don't let puddles carpet the whole world: stop once an area is crowded.
        int nearby = 0;
        for (BlockPos p : BlockPos.iterate(pos.add(-2, -1, -2), pos.add(2, 1, 2))) {
            if (world.getBlockState(p).getBlock() instanceof GooPuddleBlock && ++nearby > 4) return;
        }
        BlockPos target = pos.add(random.nextInt(3) - 1, random.nextInt(3) - 1, random.nextInt(3) - 1);
        if (world.getBlockState(target).isAir() && canPlaceAt(state, world, target)) {
            world.setBlockState(target, state);
        }
    }
}
