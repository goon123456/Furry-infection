package com.latexoutbreak.security;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/**
 * Lockdown Alarm: senses goo creatures and transformed players within 12 blocks. While it sounds it wails, flashes the
 * red lab lights around it, gives out a redstone signal, and slams and locks every door within 16 blocks. Only a Red
 * keycard opens a locked door. It goes quiet 10 seconds after the last creature leaves.
 */
public class AlarmBlock extends BaseEntityBlock implements com.latexoutbreak.power.PowerConsumer {
    public static final MapCodec<AlarmBlock> CODEC = simpleCodec(AlarmBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        SHAPES.put(Direction.DOWN, Block.box(4, 10, 4, 12, 16, 12));
        SHAPES.put(Direction.UP, Block.box(4, 0, 4, 12, 6, 12));
        SHAPES.put(Direction.NORTH, Block.box(4, 4, 10, 12, 12, 16));
        SHAPES.put(Direction.SOUTH, Block.box(4, 4, 0, 12, 12, 6));
        SHAPES.put(Direction.WEST, Block.box(10, 4, 4, 16, 12, 12));
        SHAPES.put(Direction.EAST, Block.box(0, 4, 4, 6, 12, 12));
    }

    public AlarmBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.DOWN).setValue(ACTIVE, false).setValue(OFFLINE, false));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ACTIVE, OFFLINE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getClickedFace());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override protected boolean isSignalSource(BlockState state) { return true; }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return state.getValue(ACTIVE) ? 15 : 0;
    }

    public static int light(BlockState state) {
        return state.getValue(ACTIVE) ? 12 : 3;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AlarmBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, SecurityRegistry.ALARM_BE.get(), AlarmBlockEntity::serverTick);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock())) {
            if (level.getBlockEntity(pos) instanceof AlarmBlockEntity alarm) alarm.stop(level);
            Lockdown.stop(level, pos);
        }
        super.onRemove(state, level, pos, newState, moving);
    }
}
