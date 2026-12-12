package com.latexoutbreak.power;

import com.latexoutbreak.ModSounds;
import com.latexoutbreak.security.WallDeviceBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Breaker Box: one power zone. Generators feed it, and the devices linked to it only work while it's live. Use it to
 * throw the switch; a redstone signal trips it too. POWERED here means "live" (the lamp on the front).
 */
public class BreakerBlock extends WallDeviceBlock {
    public static final BooleanProperty ON = BlockStateProperties.ENABLED;

    public BreakerBlock(Properties properties) {
        super(Block.box(3, 1, 13, 13, 15, 16), properties, BreakerBlock::new);
        registerDefaultState(defaultBlockState().setValue(ON, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ON);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            boolean on = !state.getValue(ON);
            level.setBlock(pos, state.setValue(ON, on), Block.UPDATE_ALL);
            level.playSound(null, pos, ModSounds.POWER_SWITCH.get(), SoundSource.BLOCKS, 0.9f, on ? 1.1f : 0.85f);
            if (level.getBlockEntity(pos) instanceof BreakerBlockEntity breaker) {
                player.displayClientMessage(breaker.describe(level, level.getBlockState(pos)), true);
                breaker.update(level, pos, level.getBlockState(pos));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** A creature tore at it: the switch flips off. */
    public static void trip(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof BreakerBlock) || !state.getValue(ON)) return;
        level.setBlock(pos, state.setValue(ON, false), Block.UPDATE_ALL);
        level.playSound(null, pos, ModSounds.POWER_SWITCH.get(), SoundSource.BLOCKS, 1f, 0.7f);
        level.playSound(null, pos, ModSounds.POWER_SPARK.get(), SoundSource.BLOCKS, 1f, 1f);
        if (level instanceof ServerLevel server) {
            server.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,
                    pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 20, 0.3, 0.3, 0.3, 0.2);
        }
    }

    @Override public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new BreakerBlockEntity(pos, state); }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, PowerRegistry.BREAKER_BE.get(), BreakerBlockEntity::serverTick);
    }

    // Lamps and switches don't send redstone.
    @Override protected boolean isSignalSource(BlockState state) { return false; }
    @Override protected int getSignal(BlockState s, BlockGetter l, BlockPos p, Direction d) { return 0; }
    @Override protected int getDirectSignal(BlockState s, BlockGetter l, BlockPos p, Direction d) { return 0; }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel server) {
            // Its devices are cut loose: unlinked devices always have power.
            for (BlockPos device : java.util.List.copyOf(PowerGrid.get(server).removeBreaker(pos))) Power.notify(level, device, true);
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    static Component onOff(boolean on) {
        return Component.translatable(on ? "status.latexoutbreak.on" : "status.latexoutbreak.off");
    }
}
