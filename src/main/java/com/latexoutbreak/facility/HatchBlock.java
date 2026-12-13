package com.latexoutbreak.facility;

import com.latexoutbreak.power.Power;
import com.latexoutbreak.power.PowerConsumer;
import com.latexoutbreak.security.Lockdown;
import com.latexoutbreak.security.SecureAccess;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * A heavy maintenance hatch for floors and ceilings, placed like a trapdoor. The wheel spins, the latch draws back and
 * the lid swings up on its hinge (on the side opposite the way it faces). While it's open the shaft counts as a
 * ladder. Opens by hand or redstone, runs on facility power if it's linked to a breaker.
 */
public class HatchBlock extends BaseEntityBlock implements PowerConsumer, LinkableDoor {
    public static final MapCodec<HatchBlock> CODEC = simpleCodec(HatchBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Half> HALF = BlockStateProperties.HALF;
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    public static final BooleanProperty PASSABLE = BigDoorBlock.PASSABLE;

    private static final VoxelShape TOP = Block.box(0, 13, 0, 16, 16, 16);
    private static final VoxelShape BOTTOM = Block.box(0, 0, 0, 16, 3, 16);
    private static final Map<Direction, VoxelShape> RAISED = ShapeUtil.horizontal(Block.box(0, 0, 13, 16, 16, 16));

    public HatchBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, Half.TOP)
                .setValue(OPEN, false).setValue(POWERED, false).setValue(PASSABLE, false));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALF, OPEN, POWERED, PASSABLE);
    }

    // ---- shape --------------------------------------------------------------------------------

    private static VoxelShape closedShape(BlockState state) {
        return state.getValue(HALF) == Half.TOP ? TOP : BOTTOM;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(PASSABLE) ? RAISED.get(state.getValue(FACING)) : closedShape(state);
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return Shapes.empty();
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return type == PathComputationType.LAND ? state.getValue(PASSABLE) || state.getValue(HALF) == Half.BOTTOM : type == PathComputationType.AIR;
    }

    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    public boolean isLadder(BlockState state, LevelReader level, BlockPos pos, LivingEntity entity) {
        return state.getValue(PASSABLE);
    }

    AABB closedBox(BlockPos pos, BlockState state) {
        return closedShape(state).bounds().move(pos);
    }

    // ---- placing (like a trapdoor) ------------------------------------------------------------

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction face = ctx.getClickedFace();
        BlockState state = defaultBlockState();
        if (!ctx.replacingClickedOnBlock() && face.getAxis().isHorizontal()) {
            state = state.setValue(FACING, face).setValue(HALF, ctx.getClickLocation().y - ctx.getClickedPos().getY() > 0.5 ? Half.TOP : Half.BOTTOM);
        } else {
            state = state.setValue(FACING, ctx.getHorizontalDirection().getOpposite()).setValue(HALF, face == Direction.UP ? Half.BOTTOM : Half.TOP);
        }
        boolean powered = ctx.getLevel().hasNeighborSignal(ctx.getClickedPos());
        return state.setValue(POWERED, powered).setValue(OPEN, powered);
    }

    // ---- opening ------------------------------------------------------------------------------

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!Power.isPowered(level, pos)) {
            Power.deny(level, pos, player);
        } else if (!state.getValue(OPEN) && Lockdown.isLocked(level, pos)) {
            SecureAccess.denyLockdown(level, pos, player);
        } else {
            setDoorOpen(level, pos, !state.getValue(OPEN));
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void setDoorOpen(Level level, BlockPos pos, boolean open) {
        BlockState state = level.getBlockState(pos);
        if (!state.is(this) || state.getValue(OPEN) == open) return;
        level.setBlock(pos, state.setValue(OPEN, open).setValue(PASSABLE, state.getValue(PASSABLE) && open), Block.UPDATE_ALL);
    }

    void setPassable(Level level, BlockPos pos, BlockState state, boolean passable) {
        if (state.getValue(PASSABLE) != passable) level.setBlock(pos, state.setValue(PASSABLE, passable), Block.UPDATE_ALL);
    }

    @Override public BlockPos base(BlockPos pos, BlockState state) { return pos.immutable(); }
    @Override public boolean isDoorOpen(BlockState state) { return state.getValue(OPEN); }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        if (level.isClientSide) return;
        boolean powered = level.hasNeighborSignal(pos);
        if (powered == state.getValue(POWERED)) return;
        level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
        if (powered && Lockdown.isLocked(level, pos)) return;
        if (!Power.isPowered(level, pos)) return;
        setDoorOpen(level, pos, powered);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) { }

    // ---- block entity -------------------------------------------------------------------------

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HatchBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, FacilityRegistry.HATCH_BE.get(), level.isClientSide ? HatchBlockEntity::clientTick : HatchBlockEntity::serverTick);
    }
}
