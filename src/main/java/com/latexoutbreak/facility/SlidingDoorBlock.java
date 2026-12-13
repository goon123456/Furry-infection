package com.latexoutbreak.facility;

import com.mojang.serialization.MapCodec;
import com.latexoutbreak.security.Lockdown;
import com.latexoutbreak.security.SecureAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * A two-block-tall lab door whose two panels slide apart into the walls. The frame is a normal block model; the
 * panels are drawn by {@code SlidingDoorRenderer} so they can move.
 * <ul>
 *   <li>Lab door: opens and closes by hand or with redstone.</li>
 *   <li>Security door: only a Keycard (or redstone) opens it, and it closes again by itself after 3 seconds.</li>
 * </ul>
 * Creatures can't open either kind.
 */
public class SlidingDoorBlock extends BaseEntityBlock implements com.latexoutbreak.power.PowerConsumer {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    private static final int AUTO_CLOSE = 60;

    private static final Map<Direction, VoxelShape> CLOSED = ShapeUtil.horizontal(Block.box(0, 0, 6.5, 16, 16, 9.5));
    private static final Map<Direction, VoxelShape> JAMBS = ShapeUtil.horizontal(
            Shapes.or(Block.box(0, 0, 6.5, 1, 16, 9.5), Block.box(15, 0, 6.5, 16, 16, 9.5)));

    private final boolean keycard;
    private final MapCodec<SlidingDoorBlock> codec;

    public SlidingDoorBlock(boolean keycard, Properties properties) {
        super(properties);
        this.keycard = keycard;
        this.codec = simpleCodec(p -> new SlidingDoorBlock(keycard, p));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, DoubleBlockHalf.LOWER)
                .setValue(OPEN, false).setValue(POWERED, false).setValue(SecureAccess.CLEARANCE, 1));
    }

    public boolean needsKeycard() { return keycard; }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return codec; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALF, OPEN, POWERED, SecureAccess.CLEARANCE);
    }

    // ---- shape --------------------------------------------------------------------------------

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return (state.getValue(OPEN) ? JAMBS : CLOSED).get(state.getValue(FACING));
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return type != PathComputationType.WATER && state.getValue(OPEN);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    // ---- placing and breaking (same rules as vanilla doors) ------------------------------------

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockPos pos = ctx.getClickedPos();
        Level level = ctx.getLevel();
        if (pos.getY() >= level.getMaxBuildHeight() - 1 || !level.getBlockState(pos.above()).canBeReplaced(ctx)) return null;
        boolean powered = level.hasNeighborSignal(pos) || level.hasNeighborSignal(pos.above());
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection()).setValue(POWERED, powered).setValue(OPEN, powered);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(HALF) == DoubleBlockHalf.UPPER) {
            BlockState below = level.getBlockState(pos.below());
            return below.is(this) && below.getValue(HALF) == DoubleBlockHalf.LOWER;
        }
        return true;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        DoubleBlockHalf half = state.getValue(HALF);
        if (dir.getAxis() == Direction.Axis.Y && (half == DoubleBlockHalf.LOWER) == (dir == Direction.UP)) {
            return neighbor.is(this) && neighbor.getValue(HALF) != half ? neighbor.setValue(HALF, half) : Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, dir, neighbor, level, pos, neighborPos);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && (player.isCreative() || !player.hasCorrectToolForDrops(state))) {
            // Breaking the top half in creative mustn't let the bottom half drop the door.
            if (state.getValue(HALF) == DoubleBlockHalf.UPPER) {
                BlockPos below = pos.below();
                BlockState lower = level.getBlockState(below);
                if (lower.is(this) && lower.getValue(HALF) == DoubleBlockHalf.LOWER) {
                    level.setBlock(below, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                    level.levelEvent(player, 2001, below, Block.getId(lower));
                }
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    // ---- opening ------------------------------------------------------------------------------

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!com.latexoutbreak.power.Power.isPowered(level, pos)) {
            com.latexoutbreak.power.Power.deny(level, pos, player);
        } else if (keycard) {
            SecureAccess.deny(level, pos, player, Component.translatable("message.latexoutbreak.access_denied"));
        } else if (!state.getValue(OPEN) && Lockdown.isLocked(level, pos)) {
            SecureAccess.denyLockdown(level, pos, player);
        } else {
            setOpen(level, state, pos, !state.getValue(OPEN));
        }
        return InteractionResult.CONSUME;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!keycard) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        BlockPos lower = state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
        if (!com.latexoutbreak.power.Power.isPowered(level, pos)) {
            com.latexoutbreak.power.Power.deny(level, pos, player);
            return ItemInteractionResult.CONSUME;
        }
        SecureAccess.Result result = SecureAccess.useCard(level, pos, state, player, stack, c -> {
            for (BlockPos p : new BlockPos[]{lower, lower.above()}) {
                BlockState s = level.getBlockState(p);
                if (s.is(this)) level.setBlock(p, s.setValue(SecureAccess.CLEARANCE, c), Block.UPDATE_CLIENTS);
            }
        });
        if (result == SecureAccess.Result.OPEN) {
            setOpen(level, state, pos, true);
            level.scheduleTick(lower, this, AUTO_CLOSE);
        }
        return ItemInteractionResult.CONSUME;
    }

    public void setOpen(Level level, BlockState state, BlockPos pos, boolean open) {
        if (!state.is(this) || state.getValue(OPEN) == open) return;
        level.setBlock(pos, state.setValue(OPEN, open), Block.UPDATE_CLIENTS | Block.UPDATE_IMMEDIATE);
        BlockPos other = state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos.above() : pos.below();
        BlockState otherState = level.getBlockState(other);
        if (otherState.is(this)) level.setBlock(other, otherState.setValue(OPEN, open), Block.UPDATE_CLIENTS | Block.UPDATE_IMMEDIATE);
        if (!open) {
            // the panels snap shut on anything in the way
            BlockPos lower = state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
            DoorCrush.apply(level, CLOSED.get(state.getValue(FACING)).bounds().move(lower).expandTowards(0, 1, 0), state.getValue(FACING), true);
        }
        level.playSound(null, pos, open ? SoundEvents.PISTON_EXTEND : SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.35f, 1.7f);
        level.playSound(null, pos, open ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.6f, 1.3f);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (keycard && state.getValue(OPEN) && !state.getValue(POWERED) && com.latexoutbreak.power.Power.isPowered(level, pos)) setOpen(level, state, pos, false);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        BlockPos other = state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos.above() : pos.below();
        boolean powered = level.hasNeighborSignal(pos) || level.hasNeighborSignal(other);
        if (powered == state.getValue(POWERED) || defaultBlockState().is(block)) return;
        BlockState updated = state.setValue(POWERED, powered);
        level.setBlock(pos, updated, Block.UPDATE_CLIENTS);
        BlockState otherState = level.getBlockState(other);
        if (otherState.is(this)) level.setBlock(other, otherState.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
        if (powered && Lockdown.isLocked(level, pos)) return;
        if (!com.latexoutbreak.power.Power.isPowered(level, pos)) return;
        setOpen(level, updated, pos, powered);
    }

    /** Doors freeze where they are without power; a secure door left open shuts once the power is back. */
    @Override
    public void onPowerChanged(Level level, BlockPos pos, BlockState state, boolean powered) {
        if (powered && keycard && state.getValue(OPEN) && !state.getValue(POWERED)) level.scheduleTick(pos, this, AUTO_CLOSE);
    }

    // ---- block entity (lower half only: it animates the panels) --------------------------------

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new SlidingDoorBlockEntity(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (!level.isClientSide) return null;
        return createTickerHelper(type, FacilityRegistry.SLIDING_DOOR_BE.get(), SlidingDoorBlockEntity::clientTick);
    }
}
