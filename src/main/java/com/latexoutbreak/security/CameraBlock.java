package com.latexoutbreak.security;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** A security camera on a wall bracket. Its head sweeps from side to side; any monitor nearby can watch through it. */
public class CameraBlock extends WallDeviceBlock implements com.latexoutbreak.power.PowerConsumer {
    public CameraBlock(Properties properties) {
        super(Block.box(4, 6, 6, 12, 14, 16), properties, CameraBlock::new);
        registerDefaultState(defaultBlockState().setValue(OFFLINE, false));
    }

    @Override
    protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(OFFLINE);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CameraBlockEntity(pos, state);
    }

    @Override protected boolean isSignalSource(BlockState state) { return false; }
}
