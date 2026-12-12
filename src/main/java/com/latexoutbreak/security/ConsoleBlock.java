package com.latexoutbreak.security;


import com.latexoutbreak.network.ConsoleStatusPayload;
import com.latexoutbreak.power.Power;
import com.latexoutbreak.power.PowerConsumer;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * Security Console: the facility's central computer. Link doors, alarms, cameras and the rest to it with a Facility
 * Linker, then use it to see their status, lock the whole facility down, or throw every door open to evacuate.
 * Anyone can read it; giving orders takes a keycard at the console's clearance (sneak-use a card to set it).
 */
public class ConsoleBlock extends BaseEntityBlock implements PowerConsumer {
    public static final MapCodec<ConsoleBlock> CODEC = simpleCodec(ConsoleBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Shown on the main screen: a red LOCKDOWN banner or amber evacuation arrows. */
    public static final net.minecraft.world.level.block.state.properties.EnumProperty<ConsoleBlockEntity.Mode> MODE =
            net.minecraft.world.level.block.state.properties.EnumProperty.create("mode", ConsoleBlockEntity.Mode.class);
    private static final Map<Direction, VoxelShape> SHAPES = Shapes2.horizontal(
            Shapes.or(Block.box(0, 0, 1, 16, 8, 16), Block.box(0, 8, 10, 16, 16, 16)));

    public ConsoleBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OFFLINE, false)
                .setValue(SecureAccess.CLEARANCE, 1).setValue(MODE, ConsoleBlockEntity.Mode.NORMAL));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OFFLINE, SecureAccess.CLEARANCE, MODE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (Clearance.level(stack) == 0 || !player.isShiftKeyDown()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) {
            SecureAccess.useCard(level, pos, state, player, stack,
                    c -> level.setBlock(pos, level.getBlockState(pos).setValue(SecureAccess.CLEARANCE, c), Block.UPDATE_ALL));
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            if (state.getValue(OFFLINE)) Power.deny(level, pos, player);
            else sendStatus(sp, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    static void sendStatus(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.serverLevel();
        BlockState state = level.getBlockState(pos);
        if (!(level.getBlockEntity(pos) instanceof ConsoleBlockEntity console)) return;
        PacketDistributor.sendToPlayer(player, new ConsoleStatusPayload(pos, console.mode().ordinal(), state.getValue(SecureAccess.CLEARANCE),
                !state.getValue(OFFLINE), console.status(level)));
    }

    /** A button pressed on the console screen. */
    public static void handleAction(ServerPlayer player, BlockPos pos, int action) {
        ServerLevel level = player.serverLevel();
        if (player.distanceToSqr(pos.getCenter()) > 64 || !(level.getBlockEntity(pos) instanceof ConsoleBlockEntity console)) return;
        BlockState state = level.getBlockState(pos);
        if (state.getValue(OFFLINE)) {
            Power.deny(level, pos, player);
            return;
        }
        if (action > 0 && action <= ConsoleBlockEntity.Mode.values().length) {
            int needed = state.getValue(SecureAccess.CLEARANCE);
            if (!hasClearance(player, needed)) {
                SecureAccess.deny(level, pos, player, Component.translatable("message.latexoutbreak.needs_clearance", Clearance.of(needed).title()));
            } else {
                console.setMode(level, ConsoleBlockEntity.Mode.values()[action - 1]);
            }
        }
        sendStatus(player, pos);
    }

    /** Creative players, or anyone carrying a keycard of at least {@code needed}. */
    static boolean hasClearance(Player player, int needed) {
        if (player.isCreative()) return true;
        for (ItemStack s : player.getInventory().items) if (Clearance.level(s) >= needed) return true;
        return Clearance.level(player.getOffhandItem()) >= needed;
    }

    @Override public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new ConsoleBlockEntity(pos, state); }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, SecurityRegistry.CONSOLE_BE.get(), ConsoleBlockEntity::serverTick);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof ConsoleBlockEntity console) console.release(level);
        super.onRemove(state, level, pos, newState, moving);
    }
}
