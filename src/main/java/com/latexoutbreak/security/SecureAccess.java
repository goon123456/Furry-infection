package com.latexoutbreak.security;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

import java.util.function.IntConsumer;

/**
 * Shared rules for anything a keycard opens. A card opens things that need its level or lower. Sneak-using a card
 * sets the required level to that card's (you need at least the current level, or creative mode). During a lockdown
 * only a Red card gets through.
 */
public final class SecureAccess {
    public static final IntegerProperty CLEARANCE = IntegerProperty.create("clearance", 1, 3);

    public enum Result { OPEN, DENIED, SET }

    public static Result useCard(Level level, BlockPos pos, BlockState state, Player player, ItemStack stack, IntConsumer setClearance) {
        int card = Clearance.level(stack);
        int needed = state.getValue(CLEARANCE);
        if (card > 0 && player.isShiftKeyDown() && (card >= needed || player.isCreative())) {
            setClearance.accept(card);
            level.playSound(null, pos, SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.BLOCKS, 0.6f, 1.2f + card * 0.2f);
            player.displayClientMessage(Component.translatable("message.latexoutbreak.clearance_set", Clearance.of(card).title()), true);
            return Result.SET;
        }
        if (card < needed) {
            deny(level, pos, player, card == 0 ? Component.translatable("message.latexoutbreak.access_denied")
                    : Component.translatable("message.latexoutbreak.needs_clearance", Clearance.of(needed).title()));
            return Result.DENIED;
        }
        if (card < Clearance.RED.level && Lockdown.isLocked(level, pos)) {
            denyLockdown(level, pos, player);
            return Result.DENIED;
        }
        level.playSound(null, pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.6f, 1.8f);
        return Result.OPEN;
    }

    public static void deny(Level level, BlockPos pos, Player player, Component why) {
        level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.8f, 0.5f);
        player.displayClientMessage(why.copy().withStyle(ChatFormatting.RED), true);
    }

    public static void denyLockdown(Level level, BlockPos pos, Player player) {
        deny(level, pos, player, Component.translatable("message.latexoutbreak.lockdown"));
    }

    private SecureAccess() { }
}
