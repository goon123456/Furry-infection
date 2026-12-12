package com.latexoutbreak.security;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

/** Swipe a keycard with enough clearance and it sends a 2 second redstone pulse. Locks anything you wire it to. */
public class CardReaderBlock extends WallDeviceBlock implements com.latexoutbreak.power.PowerConsumer {
    public CardReaderBlock(Properties properties) {
        super(Block.box(4, 2, 13, 12, 14, 16), properties, CardReaderBlock::new);
        registerDefaultState(defaultBlockState().setValue(SecureAccess.CLEARANCE, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(SecureAccess.CLEARANCE);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (Clearance.level(stack) == 0) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        if (!com.latexoutbreak.power.Power.isPowered(level, pos)) {
            com.latexoutbreak.power.Power.deny(level, pos, player);
            return ItemInteractionResult.CONSUME;
        }
        SecureAccess.Result r = SecureAccess.useCard(level, pos, state, player, stack,
                c -> level.setBlock(pos, level.getBlockState(pos).setValue(SecureAccess.CLEARANCE, c), Block.UPDATE_ALL));
        if (r == SecureAccess.Result.OPEN && !state.getValue(POWERED)) pulse(level, pos, level.getBlockState(pos), 40);
        return ItemInteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            SecureAccess.deny(level, pos, player, Component.translatable("message.latexoutbreak.needs_clearance",
                    Clearance.of(state.getValue(SecureAccess.CLEARANCE)).title()));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
