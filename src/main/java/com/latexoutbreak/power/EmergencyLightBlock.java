package com.latexoutbreak.power;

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

/** A battery lamp: dark while its breaker is live, glowing red when the power goes. Link it to a Breaker Box. */
public class EmergencyLightBlock extends DirectionalBlock implements PowerConsumer {
    public static final MapCodec<EmergencyLightBlock> CODEC = simpleCodec(EmergencyLightBlock::new);
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        SHAPES.put(Direction.DOWN, Block.box(3, 12, 5, 13, 16, 11));
        SHAPES.put(Direction.UP, Block.box(3, 0, 5, 13, 4, 11));
        SHAPES.put(Direction.NORTH, Block.box(3, 5, 12, 13, 11, 16));
        SHAPES.put(Direction.SOUTH, Block.box(3, 5, 0, 13, 11, 4));
        SHAPES.put(Direction.WEST, Block.box(12, 5, 3, 16, 11, 13));
        SHAPES.put(Direction.EAST, Block.box(0, 5, 3, 4, 11, 13));
    }

    public EmergencyLightBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.DOWN).setValue(LIT, false));
    }

    @Override protected MapCodec<? extends DirectionalBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getClickedFace());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    public void onPowerChanged(Level level, BlockPos pos, BlockState state, boolean powered) {
        if (state.getValue(LIT) == powered) level.setBlock(pos, state.setValue(LIT, !powered), Block.UPDATE_CLIENTS);
    }

    public static int light(BlockState state) {
        return state.getValue(LIT) ? 10 : 0;
    }
}
