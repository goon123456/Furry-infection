package com.latexoutbreak.facility;

import com.latexoutbreak.security.Lockdown;
import com.latexoutbreak.security.SecureAccess;
import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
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
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * A big door made of several blocks in one plane. Every block knows its column and row; the bottom-left block (from
 * the placer's point of view) holds the block entity that animates and draws the moving parts. The door extends up
 * and to the right of where it's placed. Opens by hand or redstone; secure versions need a Keycard (or redstone) and
 * close again by themselves. Creatures can only force open a door that has lost its power.
 */
public class BigDoorBlock extends BaseEntityBlock implements com.latexoutbreak.power.PowerConsumer {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty COL = IntegerProperty.create("col", 0, 3);
    public static final IntegerProperty ROW = IntegerProperty.create("row", 0, 2);
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    /** Set by the block entity once the door has opened far enough to walk through; cleared as soon as it starts closing. */
    public static final BooleanProperty PASSABLE = BooleanProperty.create("passable");
    /** How many blocks wide this door is (shutters fit openings 2 to 4 wide; other doors always use their full width). */
    public static final IntegerProperty WIDTH = IntegerProperty.create("width", 1, 4);

    private final BigDoorType type;
    private final boolean secure;
    private final Map<Direction, VoxelShape> closed;
    private final MapCodec<BigDoorBlock> codec;

    public BigDoorBlock(BigDoorType type, boolean secure, Properties properties) {
        super(properties);
        this.type = type;
        this.secure = secure;
        this.closed = ShapeUtil.horizontal(Block.box(0, 0, type.z0, 16, 16, type.z1));
        this.codec = simpleCodec(p -> new BigDoorBlock(type, secure, p));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(COL, 0).setValue(ROW, 0)
                .setValue(OPEN, false).setValue(POWERED, false).setValue(PASSABLE, false).setValue(WIDTH, type.width).setValue(SecureAccess.CLEARANCE, 1));
    }

    public BigDoorType type() { return type; }
    public boolean secure() { return secure; }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return codec; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, COL, ROW, OPEN, POWERED, PASSABLE, WIDTH, SecureAccess.CLEARANCE);
    }

    // ---- geometry -----------------------------------------------------------------------------

    public static Direction right(Direction facing) { return facing.getClockWise(); }

    public static BlockPos origin(BlockPos pos, BlockState state) {
        return pos.relative(right(state.getValue(FACING)), -state.getValue(COL)).below(state.getValue(ROW));
    }

    /** Every block position of the door whose bottom-left block is at {@code origin}. */
    public List<BlockPos> cells(BlockPos origin, Direction facing, int width) {
        List<BlockPos> out = new ArrayList<>();
        for (int r = 0; r < type.height; r++) {
            for (int c = 0; c < width; c++) out.add(origin.relative(right(facing), c).above(r));
        }
        return out;
    }

    public List<BlockPos> cells(BlockPos pos, BlockState state) {
        return cells(origin(pos, state), state.getValue(FACING), state.getValue(WIDTH));
    }

    /** True while this is a bulkhead, closed and sealed: goo can't creep past it. */
    public static boolean sealed(BlockState state) {
        return state.getBlock() instanceof BigDoorBlock door && door.type == BigDoorType.BULKHEAD && !state.getValue(OPEN)
                && !state.getValue(PASSABLE);
    }

    /** The space the whole door fills when it's shut, in the world. */
    public AABB closedBox(BlockPos pos, BlockState state) {
        AABB box = null;
        VoxelShape shape = closed.get(state.getValue(FACING));
        for (BlockPos p : cells(pos, state)) {
            AABB b = shape.bounds().move(p);
            box = box == null ? b : box.minmax(b);
        }
        return box;
    }

    /**
     * The origin of the airlock door that pairs with the one at {@code origin}: the nearest airlock door facing along
     * the same line, 2 to 12 blocks in front of or behind it. Null if there isn't one.
     */
    public static @Nullable BlockPos findPartner(Level level, BlockPos origin, BlockState state) {
        if (!(state.getBlock() instanceof BigDoorBlock door) || door.type != BigDoorType.AIRLOCK) return null;
        Direction facing = state.getValue(FACING);
        Direction right = right(facing);
        int width = state.getValue(WIDTH);
        for (int d = 2; d <= 12; d++) {
            for (int sign : new int[]{1, -1}) {
                for (int lat = -1; lat <= width; lat++) {
                    BlockPos p = origin.relative(facing, d * sign).relative(right, lat);
                    BlockState s = level.getBlockState(p);
                    if (s.getBlock() instanceof BigDoorBlock other && other.type == BigDoorType.AIRLOCK
                            && s.getValue(FACING).getAxis() == facing.getAxis()) {
                        BlockPos o = origin(p, s);
                        if (!o.equals(origin)) return o;
                    }
                }
            }
        }
        return null;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(PASSABLE) ? Shapes.empty() : closed.get(state.getValue(FACING));
    }

    @Override
    protected VoxelShape getInteractionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return closed.get(state.getValue(FACING));
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return Shapes.empty();
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return type != PathComputationType.WATER && state.getValue(PASSABLE);
    }

    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    // ---- placing and breaking -----------------------------------------------------------------

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Level level = ctx.getLevel();
        Direction facing = ctx.getHorizontalDirection();
        BlockPos origin = ctx.getClickedPos();
        // Shutters shrink to fit a narrower opening; everything else needs its full size.
        for (int width = type.width; width >= type.minWidth; width--) {
            if (!fits(ctx, origin, facing, width)) continue;
            boolean powered = false;
            for (BlockPos p : cells(origin, facing, width)) powered |= level.hasNeighborSignal(p);
            return defaultBlockState().setValue(FACING, facing).setValue(WIDTH, width).setValue(POWERED, powered).setValue(OPEN, powered);
        }
        return null;
    }

    private boolean fits(BlockPlaceContext ctx, BlockPos origin, Direction facing, int width) {
        Level level = ctx.getLevel();
        for (BlockPos p : cells(origin, facing, width)) {
            if (p.getY() >= level.getMaxBuildHeight()) return false;
            BlockState there = level.getBlockState(p);
            if (!(p.equals(origin) ? there.canBeReplaced(ctx) : there.canBeReplaced())) return false;
        }
        return true;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        Direction facing = state.getValue(FACING);
        for (int r = 0; r < type.height; r++) {
            for (int c = 0; c < state.getValue(WIDTH); c++) {
                if (r == 0 && c == 0) continue;
                level.setBlock(pos.relative(right(facing), c).above(r), state.setValue(COL, c).setValue(ROW, r), Block.UPDATE_ALL);
            }
        }
    }

    /** Breaking any block of the door removes the whole door (only the broken block drops the item). */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!newState.is(this)) {
            BlockPos origin = origin(pos, state);
            for (BlockPos p : cells(pos, state)) {
                if (p.equals(pos)) continue;
                BlockState other = level.getBlockState(p);
                if (other.is(this) && origin(p, other).equals(origin)) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                }
            }
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    // ---- opening ------------------------------------------------------------------------------

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (type == BigDoorType.ELEVATOR && player.isShiftKeyDown()) {
            if (level.getBlockEntity(origin(pos, state)) instanceof BigDoorBlockEntity be) {
                be.cycleFloor();
                player.displayClientMessage(Component.translatable("message.latexoutbreak.elevator_floor",
                        BigDoorBlockEntity.floorLabel(be.floor())).withStyle(ChatFormatting.GOLD), true);
                level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.5f, 1.6f);
            }
            return InteractionResult.CONSUME;
        }
        if (!com.latexoutbreak.power.Power.isPowered(level, pos)) {
            com.latexoutbreak.power.Power.deny(level, pos, player);
        } else if (secure) {
            SecureAccess.deny(level, pos, player, Component.translatable("message.latexoutbreak.access_denied"));
        } else if (!state.getValue(OPEN) && Lockdown.isLocked(level, pos)) {
            SecureAccess.denyLockdown(level, pos, player);
        } else {
            setOpen(level, origin(pos, state), !state.getValue(OPEN));
        }
        return InteractionResult.CONSUME;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!secure) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        BlockPos origin = origin(pos, state);
        if (!com.latexoutbreak.power.Power.isPowered(level, pos)) {
            com.latexoutbreak.power.Power.deny(level, pos, player);
            return ItemInteractionResult.CONSUME;
        }
        SecureAccess.Result result = SecureAccess.useCard(level, pos, state, player, stack, c -> {
            for (BlockPos p : cells(pos, state)) {
                BlockState s = level.getBlockState(p);
                if (s.is(this)) level.setBlock(p, s.setValue(SecureAccess.CLEARANCE, c), Block.UPDATE_CLIENTS);
            }
        });
        if (result == SecureAccess.Result.OPEN) {
            setOpen(level, origin, true);
            // airlocks start counting once they're actually open (their decon cycle comes first)
            if (type != BigDoorType.AIRLOCK) level.scheduleTick(origin, this, type.duration + type.autoClose);
        }
        return ItemInteractionResult.CONSUME;
    }

    /** Opens or closes the whole door. Sounds come from the block entity as the animation plays. */
    public void setOpen(Level level, BlockPos origin, boolean open) {
        BlockState originState = level.getBlockState(origin);
        if (!originState.is(this)) return;
        if (type == BigDoorType.AIRLOCK && !level.isClientSide && level.getBlockEntity(origin) instanceof BigDoorBlockEntity be) {
            if (!open) {
                be.cancelCycle(level);
            } else if (!originState.getValue(OPEN) && !be.cycleReady) {
                // An airlock never has both doors open: shut the other one and spray the chamber first.
                if (be.cycling()) return;
                BlockPos partner = findPartner(level, origin, originState);
                if (partner != null) {
                    be.startCycle(level, partner);
                    return;
                }
            }
        }
        if (originState.getValue(OPEN) == open) return;
        if (open && type.selfClosing() && !level.isClientSide) level.scheduleTick(origin, this, type.duration + type.autoClose);
        for (BlockPos p : cells(origin, originState)) {
            BlockState s = level.getBlockState(p);
            if (s.is(this)) {
                // Closing makes it solid at once; opening waits for the block entity to say it's clear.
                level.setBlock(p, s.setValue(OPEN, open).setValue(PASSABLE, s.getValue(PASSABLE) && open), Block.UPDATE_ALL);
            }
        }
    }

    /** Called by the block entity once the door is open (or shut) far enough. */
    void setPassable(Level level, BlockPos origin, boolean passable) {
        BlockState originState = level.getBlockState(origin);
        if (!originState.is(this) || originState.getValue(PASSABLE) == passable) return;
        for (BlockPos p : cells(origin, originState)) {
            BlockState s = level.getBlockState(p);
            if (s.is(this)) level.setBlock(p, s.setValue(PASSABLE, passable), Block.UPDATE_ALL);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if ((secure || type.selfClosing()) && state.getValue(OPEN) && !state.getValue(POWERED) && com.latexoutbreak.power.Power.isPowered(level, pos)) {
            setOpen(level, pos, false);
        }
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        if (level.isClientSide || block == this) return;
        BlockPos origin = origin(pos, state);
        List<BlockPos> cells = cells(pos, state);
        boolean powered = false;
        for (BlockPos p : cells) powered |= level.hasNeighborSignal(p);
        if (powered == state.getValue(POWERED)) return;
        for (BlockPos p : cells) {
            BlockState s = level.getBlockState(p);
            if (s.is(this)) level.setBlock(p, s.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
        }
        if (powered && Lockdown.isLocked(level, pos)) return;
        if (!com.latexoutbreak.power.Power.isPowered(level, pos)) return;
        setOpen(level, origin, powered);
    }

    /** Doors freeze where they are without power; a secure door left open shuts once the power is back. */
    @Override
    public void onPowerChanged(Level level, BlockPos pos, BlockState state, boolean powered) {
        if (powered && (secure || type.selfClosing()) && state.getValue(OPEN) && !state.getValue(POWERED)) level.scheduleTick(pos, this, type.autoClose);
    }

    // ---- block entity (bottom-left block only) --------------------------------------------------

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(COL) == 0 && state.getValue(ROW) == 0 ? new BigDoorBlockEntity(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, FacilityRegistry.BIG_DOOR_BE.get(),
                level.isClientSide ? BigDoorBlockEntity::clientTick : BigDoorBlockEntity::serverTick);
    }
}
