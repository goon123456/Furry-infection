package com.latexoutbreak.facility;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

/**
 * A flat light panel for ceilings, walls and floors. FACING points away from the surface it's mounted on.
 * A redstone signal switches it off, so whole labs can be blacked out.
 */
public class LabLightBlock extends DirectionalBlock implements com.latexoutbreak.power.PowerConsumer {
    public static final MapCodec<LabLightBlock> CODEC = simpleCodec(LabLightBlock::new);
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        SHAPES.put(Direction.DOWN, Block.box(2, 14, 2, 14, 16, 14));
        SHAPES.put(Direction.UP, Block.box(2, 0, 2, 14, 2, 14));
        SHAPES.put(Direction.NORTH, Block.box(2, 2, 14, 14, 14, 16));
        SHAPES.put(Direction.SOUTH, Block.box(2, 2, 0, 14, 14, 2));
        SHAPES.put(Direction.WEST, Block.box(14, 2, 2, 16, 14, 14));
        SHAPES.put(Direction.EAST, Block.box(0, 2, 2, 2, 14, 14));
    }

    public LabLightBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.DOWN).setValue(LIT, true));
    }

    @Override
    protected MapCodec<? extends DirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getClickedFace())
                .setValue(LIT, !ctx.getLevel().hasNeighborSignal(ctx.getClickedPos()));
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        if (level.isClientSide) return;
        boolean lit = !level.hasNeighborSignal(pos) && com.latexoutbreak.power.Power.isPowered(level, pos);
        if (lit != state.getValue(LIT)) level.setBlock(pos, state.setValue(LIT, lit), Block.UPDATE_CLIENTS);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    public void onPowerChanged(Level level, BlockPos pos, BlockState state, boolean powered) {
        boolean lit = powered && !level.hasNeighborSignal(pos);
        if (lit != state.getValue(LIT)) level.setBlock(pos, state.setValue(LIT, lit), Block.UPDATE_CLIENTS);
    }

    public static int light(BlockState state) {
        return state.getValue(LIT) ? 15 : 0;
    }
}
