package com.latexoutbreak.facility;

import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** A thin sign plate that hangs on the wall you click (or stands facing you on a floor). */
public class WallPlateBlock extends FurnitureBlock {
    public WallPlateBlock(Properties properties) {
        super(Block.box(1, 2, 15, 15, 14, 16), properties);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction face = ctx.getClickedFace();
        Direction facing = face.getAxis().isHorizontal() ? face : ctx.getHorizontalDirection().getOpposite();
        return defaultBlockState().setValue(FACING, facing);
    }
}
