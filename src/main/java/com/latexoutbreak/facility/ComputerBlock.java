package com.latexoutbreak.facility;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;

/** A lab terminal. Use it to read a random entry from the facility's logs. */
public class ComputerBlock extends FurnitureBlock {
    public static final int LOG_ENTRIES = 14;

    public ComputerBlock(Properties properties) {
        super(Shapes.or(Block.box(1.5, 0, 9, 14.5, 12.5, 14.5), Block.box(2, 0, 2.5, 14.5, 1, 6.5)), properties);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            int entry = level.random.nextInt(LOG_ENTRIES);
            level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 0.4f, 1.6f + level.random.nextFloat() * 0.3f);
            player.sendSystemMessage(Component.translatable("lab_log.latexoutbreak.header", entry + 1).withStyle(ChatFormatting.DARK_AQUA));
            player.sendSystemMessage(Component.translatable("lab_log.latexoutbreak." + entry).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
