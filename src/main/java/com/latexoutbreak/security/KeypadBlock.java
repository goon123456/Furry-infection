package com.latexoutbreak.security;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.function.BiConsumer;

/**
 * A wall keypad. The first code typed into a new keypad becomes its code; after that the right code sends a 3 second
 * redstone pulse. Three wrong codes in a row lock it for 10 seconds. Whoever placed it (or a creative player) clears
 * the code by sneak-using it with an empty hand.
 */
public class KeypadBlock extends WallDeviceBlock implements com.latexoutbreak.power.PowerConsumer {
    /** Set by the client: opens the code screen (pos, whether a code is set). */
    public static BiConsumer<BlockPos, Boolean> openScreen = (p, b) -> { };

    public KeypadBlock(Properties properties) {
        super(Block.box(4, 2, 14, 12, 14, 16), properties, KeypadBlock::new);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new KeypadBlockEntity(pos, state);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (placer != null && level.getBlockEntity(pos) instanceof KeypadBlockEntity keypad) keypad.setOwner(placer.getUUID());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof KeypadBlockEntity keypad)) return InteractionResult.PASS;
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide && keypad.hasCode() && (keypad.isOwner(player) || player.isCreative())) {
                keypad.clearCode();
                level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 0.7f, 0.7f);
                player.displayClientMessage(Component.translatable("message.latexoutbreak.keypad_cleared"), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (level.isClientSide) openScreen.accept(pos, keypad.hasCode());
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** A code typed on the keypad screen arrives from the client. */
    public static void submit(ServerPlayer player, BlockPos pos, String code) {
        Level level = player.level();
        if (!code.matches("\\d{4}") || player.distanceToSqr(pos.getCenter()) > 64) return;
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof KeypadBlock block) || !(level.getBlockEntity(pos) instanceof KeypadBlockEntity keypad)) return;
        if (!com.latexoutbreak.power.Power.isPowered(level, pos)) {
            com.latexoutbreak.power.Power.deny(level, pos, player);
            return;
        }
        if (keypad.lockedOut(level)) {
            SecureAccess.deny(level, pos, player, Component.translatable("message.latexoutbreak.keypad_locked"));
            return;
        }
        if (!keypad.hasCode()) {
            keypad.setCode(code, player.getUUID());
            level.playSound(null, pos, SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.BLOCKS, 0.7f, 1.5f);
            player.displayClientMessage(Component.translatable("message.latexoutbreak.keypad_set").withStyle(ChatFormatting.GREEN), true);
        } else if (keypad.check(code, level)) {
            if (Lockdown.isLocked(level, pos)) {
                SecureAccess.denyLockdown(level, pos, player);
                return;
            }
            level.playSound(null, pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.7f, 1.8f);
            if (!state.getValue(POWERED)) block.pulse(level, pos, state, 60);
        } else {
            SecureAccess.deny(level, pos, player, Component.translatable("message.latexoutbreak.keypad_wrong"));
        }
    }
}
