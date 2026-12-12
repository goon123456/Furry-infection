package com.latexoutbreak.security;

import com.latexoutbreak.facility.FurnitureBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;

import java.util.function.Consumer;

/** A security monitor. Use it to watch through the cameras around it; A / D switch cameras and sneaking stops watching. */
public class MonitorBlock extends FurnitureBlock implements com.latexoutbreak.power.PowerConsumer {
    /** How far away a camera can be and still show up on a monitor. */
    public static final int RANGE = 48;
    /** Set by the client: starts watching cameras from the monitor at this position. */
    public static Consumer<BlockPos> watch = p -> { };

    public MonitorBlock(Properties properties) {
        super(Shapes.or(Block.box(2, 0, 5, 14, 2.5, 13), Block.box(1, 2.5, 4.75, 15, 13.5, 8), Block.box(2.5, 3.5, 8, 13.5, 12.5, 13.5)), properties);
        registerDefaultState(defaultBlockState().setValue(OFFLINE, false));
    }

    @Override
    protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(OFFLINE);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide && state.getValue(OFFLINE)) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.latexoutbreak.no_power")
                    .withStyle(net.minecraft.ChatFormatting.RED), true);
        } else if (level.isClientSide) {
            watch.accept(pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
