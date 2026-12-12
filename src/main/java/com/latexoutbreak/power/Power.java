package com.latexoutbreak.power;

import com.latexoutbreak.security.SecureAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Quick power checks for blocks on the grid. */
public final class Power {
    /** Server side: does the block at {@code pos} have power? Unlinked blocks always do. Client side: always true. */
    public static boolean isPowered(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server)) return true;
        return PowerGrid.get(server).isLive(Links.normalize(level, pos));
    }

    public static void deny(Level level, BlockPos pos, Player player) {
        SecureAccess.deny(level, pos, player, Component.translatable("message.latexoutbreak.no_power"));
    }

    /** Tells a device its power changed, if it's loaded and still a power consumer. */
    public static void notify(Level level, BlockPos device, boolean powered) {
        if (!level.isLoaded(device)) return;
        BlockState state = level.getBlockState(device);
        if (state.getBlock() instanceof PowerConsumer consumer) consumer.onPowerChanged(level, device, state, powered);
    }

    private Power() { }
}
