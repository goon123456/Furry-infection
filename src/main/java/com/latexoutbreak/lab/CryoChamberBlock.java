package com.latexoutbreak.lab;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;


/**
 * A cryo pod two blocks wide, two blocks deep and three blocks tall, made of 12 parts. FACING is the side the glass
 * front looks out of. Seen from the front, part (0,0,0) is the front-right-bottom block; it is the "master" that holds
 * the block entity, draws the model and drops the item. X counts to the left, Z towards the back, Y upwards.
 */
public class CryoChamberBlock extends BaseEntityBlock {
    public static final MapCodec<CryoChamberBlock> CODEC = simpleCodec(CryoChamberBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final IntegerProperty PART_X = IntegerProperty.create("part_x", 0, 1);
    public static final IntegerProperty PART_Y = IntegerProperty.create("part_y", 0, 2);
    public static final IntegerProperty PART_Z = IntegerProperty.create("part_z", 0, 1);

    public CryoChamberBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPEN, false)
                .setValue(PART_X, 0).setValue(PART_Y, 0).setValue(PART_Z, 0));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OPEN, PART_X, PART_Y, PART_Z);
    }

    // ---- geometry of the multiblock -------------------------------------------------------------

    /** Seen from the front, the direction of "left" (part X grows this way). */
    public static Direction left(Direction facing) {
        return facing.getClockWise();
    }

    /** The direction of "back" (part Z grows this way). */
    public static Direction back(Direction facing) {
        return facing.getOpposite();
    }

    public static boolean isMaster(BlockState state) {
        return state.getValue(PART_X) == 0 && state.getValue(PART_Y) == 0 && state.getValue(PART_Z) == 0;
    }

    public static BlockPos master(BlockState state, BlockPos pos) {
        Direction f = state.getValue(FACING);
        return pos.relative(left(f), -state.getValue(PART_X))
                .relative(back(f), -state.getValue(PART_Z))
                .below(state.getValue(PART_Y));
    }

    /** Every position of the pod whose master is at {@code master}. */
    public static List<BlockPos> parts(BlockPos master, Direction facing) {
        List<BlockPos> out = new ArrayList<>(12);
        for (int y = 0; y < 3; y++)
            for (int z = 0; z < 2; z++)
                for (int x = 0; x < 2; x++)
                    out.add(master.relative(left(facing), x).relative(back(facing), z).above(y));
        return out;
    }

    // ---- shape: a hollow capsule ------------------------------------------------------------------

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        int px = state.getValue(PART_X), py = state.getValue(PART_Y), pz = state.getValue(PART_Z);
        List<double[]> boxes = new ArrayList<>();
        // Boxes are drawn for a north-facing pod (front = low z). Seen from the front, left is east, so part x=0 is the
        // western block (outer wall at x=0) and part x=1 the eastern one (outer wall at x=16).
        boxes.add(px == 0 ? LabShapes.box(0, 0, 0, 2, 16, 16) : LabShapes.box(14, 0, 0, 16, 16, 16));
        if (pz == 1) boxes.add(LabShapes.box(0, 0, 13, 16, 16, 16));
        if (py == 0) boxes.add(LabShapes.box(0, 0, 0, 16, 4, 16));
        if (py == 2) boxes.add(LabShapes.box(0, 8, 0, 16, 16, 16));
        if (pz == 0 && !state.getValue(OPEN)) boxes.add(LabShapes.box(0, 0, 0, 16, 16, 2));
        return LabShapes.rotated(state.getValue(FACING), boxes.toArray(double[][]::new));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return isMaster(state) ? RenderShape.ENTITYBLOCK_ANIMATED : RenderShape.INVISIBLE;
    }

    // ---- placing and breaking all 12 parts ---------------------------------------------------------

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction facing = ctx.getHorizontalDirection().getOpposite();
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        if (pos.getY() + 2 >= level.getMaxBuildHeight()) return null;
        for (BlockPos p : parts(pos, facing)) {
            if (!p.equals(pos) && !level.getBlockState(p).canBeReplaced(ctx)) return null;
            if (!level.getWorldBorder().isWithinBounds(p)) return null;
        }
        return defaultBlockState().setValue(FACING, facing);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        Direction facing = state.getValue(FACING);
        for (int y = 0; y < 3; y++)
            for (int z = 0; z < 2; z++)
                for (int x = 0; x < 2; x++) {
                    if (x == 0 && y == 0 && z == 0) continue;
                    BlockPos p = pos.relative(left(facing), x).relative(back(facing), z).above(y);
                    level.setBlock(p, state.setValue(PART_X, x).setValue(PART_Y, y).setValue(PART_Z, z), Block.UPDATE_ALL);
                }
    }

    /** Breaking any part as a survival player drops the pod once (the master's loot table only covers the master). */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && !isMaster(state) && !player.getAbilities().instabuild && player.hasCorrectToolForDrops(state)) {
            Block.popResource(level, pos, new ItemStack(this));
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!newState.is(this)) {
            BlockPos master = master(state, pos);
            if (isMaster(state) && level.getBlockEntity(pos) instanceof CryoChamberBlockEntity chamber) chamber.release();
            super.onRemove(state, level, pos, newState, moved);
            Direction facing = state.getValue(FACING);
            for (BlockPos p : parts(master, facing)) {
                BlockState other = level.getBlockState(p);
                if (other.is(this) && other.getValue(FACING) == facing && master(other, p).equals(master)) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                }
            }
            return;
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    // ---- use -----------------------------------------------------------------------------------

    private static @Nullable CryoChamberBlockEntity chamber(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(master(state, pos)) instanceof CryoChamberBlockEntity c ? c : null;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        CryoChamberBlockEntity chamber = chamber(state, level, pos);
        if (chamber != null && stack.getItem() instanceof SyringeItem && chamber.isOccupied()) {
            if (!level.isClientSide) {
                if (SyringeItem.contents(stack).isEmpty()) chamber.extractSerum(player, stack);
                else chamber.injectOccupant(player, stack);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        CryoChamberBlockEntity chamber = chamber(state, level, pos);
        if (chamber != null) {
            if (!level.isClientSide) chamber.use(player);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    // ---- block entity --------------------------------------------------------------------------

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return isMaster(state) ? new CryoChamberBlockEntity(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (!isMaster(state)) return null;
        return createTickerHelper(type, LabRegistry.CRYO_CHAMBER_BE.get(),
                (l, p, s, be) -> { if (l.isClientSide) be.clientTick(); else be.serverTick(); });
    }
}
