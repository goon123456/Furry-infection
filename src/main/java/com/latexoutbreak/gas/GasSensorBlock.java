package com.latexoutbreak.gas;

import com.latexoutbreak.security.WallDeviceBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** A wall-mounted gas sensor: its redstone signal grows with how much gas is around it (up to 6 blocks away). */
public class GasSensorBlock extends WallDeviceBlock {
    public static final IntegerProperty POWER = BlockStateProperties.POWER;

    public GasSensorBlock(Properties properties) {
        super(Block.box(4, 4, 14, 12, 12, 16), properties, GasSensorBlock::new);
        registerDefaultState(defaultBlockState().setValue(POWER, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(POWER);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!level.isClientSide && !old.is(this)) level.scheduleTick(pos, this, 20);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.scheduleTick(pos, this, 20);
        float reading = Breathing.sense(level, pos.getCenter(), 3);
        int power = reading <= 0 ? 0 : Math.max(1, Math.round(reading * 15));
        if (power != state.getValue(POWER)) {
            BlockState updated = state.setValue(POWER, power).setValue(POWERED, power > 0);
            level.setBlock(pos, updated, Block.UPDATE_ALL);
            updateNeighbours(level, pos, updated);
        }
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return state.getValue(POWER);
    }

    @Override
    protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return direction == state.getValue(FACING) ? state.getValue(POWER) : 0;
    }
}
