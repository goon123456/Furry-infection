package com.latexoutbreak.block;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.entity.LatexBeast;
import com.latexoutbreak.infection.Infection;
import com.latexoutbreak.infection.Strain;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A thin, sticky puddle of latex. Slows and infects anything that walks through it, and slowly spreads. */
public class GooPuddleBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 1, 16);
    private final Strain strain;

    public GooPuddleBlock(Strain strain, Properties settings) {
        super(settings);
        this.strain = strain;
    }

    public Strain strain() { return strain; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader world, BlockPos pos) {
        BlockPos below = pos.below();
        return world.getBlockState(below).isFaceSturdy(world, below, Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                                   LevelAccessor world, BlockPos pos, BlockPos neighborPos) {
        return canSurvive(state, world, pos) ? state : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
    }

    @Override
    protected void entityInside(BlockState state, Level world, BlockPos pos, Entity entity) {
        if (!(entity instanceof LivingEntity) || entity instanceof LatexBeast) return;
        if (entity instanceof ServerPlayer player) {
            if (Infection.isTransformed(player) && Infection.get(player).has(strain)) return; // home sweet goo
            if (world.getGameTime() % 20 == 0) Infection.infect(player, strain, 3, Infection.Source.PUDDLE);
        }
        entity.makeStuckInBlock(state, new Vec3(0.7, 1.0, 0.7));
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel world, BlockPos pos, RandomSource random) {
        if (!world.getGameRules().getBoolean(LatexOutbreak.DO_GOO_SPREAD) || random.nextInt(4) != 0) return;
        // Don't let puddles carpet the whole world: stop once an area is crowded.
        int nearby = 0;
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-2, -1, -2), pos.offset(2, 1, 2))) {
            if (world.getBlockState(p).getBlock() instanceof GooPuddleBlock && ++nearby > 4) return;
        }
        BlockPos target = pos.offset(random.nextInt(3) - 1, random.nextInt(3) - 1, random.nextInt(3) - 1);
        if (world.getBlockState(target).isAir() && canSurvive(state, world, target) && !nearSealedBulkhead(world, target)) {
            world.setBlockAndUpdate(target, state);
        }
    }

    /** Sealed bulkheads are airtight: goo can't creep into the blocks around one. */
    private static boolean nearSealedBulkhead(ServerLevel world, BlockPos pos) {
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
            if (com.latexoutbreak.facility.BigDoorBlock.sealed(world.getBlockState(p))) return true;
        }
        return false;
    }
}
