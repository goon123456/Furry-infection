package com.latexoutbreak.facility;

import com.latexoutbreak.power.PowerConsumer;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A 3x3, two-block-tall revolving glass door. Curved glass walls close off two sides of the drum; you walk in
 * through one of the open sides and the slowly turning wings carry you round and out the other. It stops while it
 * has a redstone signal, during a lockdown, or without power. The middle bottom block holds the block entity.
 */
public class RevolvingDoorBlock extends BaseEntityBlock implements PowerConsumer {
    public static final MapCodec<RevolvingDoorBlock> CODEC = simpleCodec(RevolvingDoorBlock::new);
    /** The way you walk through it. */
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    public static final IntegerProperty PX = IntegerProperty.create("px", 0, 2);
    public static final IntegerProperty PZ = IntegerProperty.create("pz", 0, 2);
    public static final IntegerProperty PY = IntegerProperty.create("py", 0, 1);
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    /** Inner radius of the drum, in blocks. The wings reach just short of it. */
    public static final double RADIUS = 23 / 16.0;
    public static final double WING = 22 / 16.0;
    /** The glass walls cover this many degrees either side of the closed axis. */
    public static final double WALL_SPAN = 50;

    private static final VoxelShape[][][][] SHAPES = new VoxelShape[2][3][3][2];

    static {
        for (Direction.Axis axis : new Direction.Axis[]{Direction.Axis.X, Direction.Axis.Z}) {
            int a = axis == Direction.Axis.X ? 0 : 1;
            for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++) for (int y = 0; y < 2; y++) SHAPES[a][x][z][y] = Shapes.empty();
            // curved glass walls: short posts along two arcs of the drum (the closed sides)
            for (double deg = -WALL_SPAN; deg <= WALL_SPAN + 0.01; deg += 6.25) {
                for (int side : new int[]{0, 180}) {
                    // for passage along Z the walls face +x and -x; for passage along X they face +z and -z
                    double ang = Math.toRadians(deg + side + (axis == Direction.Axis.Z ? 0 : 90));
                    double px = 24 + Math.cos(ang) * 23.75;
                    double pz = 24 + Math.sin(ang) * 23.75;
                    int cx = Math.min(2, Math.max(0, (int) Math.floor(px / 16)));
                    int cz = Math.min(2, Math.max(0, (int) Math.floor(pz / 16)));
                    double lx = px - cx * 16;
                    double lz = pz - cz * 16;
                    VoxelShape post = Block.box(Math.max(0, lx - 1), 0, Math.max(0, lz - 1), Math.min(16, lx + 1), 16, Math.min(16, lz + 1));
                    for (int y = 0; y < 2; y++) SHAPES[a][cx][cz][y] = Shapes.or(SHAPES[a][cx][cz][y], post);
                }
            }
            // the centre post and the canopy over everything
            SHAPES[a][1][1][0] = Shapes.or(SHAPES[a][1][1][0], Block.box(6, 0, 6, 10, 16, 10));
            SHAPES[a][1][1][1] = Shapes.or(SHAPES[a][1][1][1], Block.box(6, 0, 6, 10, 15.5, 10));
            for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++) {
                SHAPES[a][x][z][1] = Shapes.or(SHAPES[a][x][z][1], Block.box(0, 15.5, 0, 16, 16, 16));   // thin, so 1.95-tall mobs fit under it
                SHAPES[a][x][z][0] = SHAPES[a][x][z][0].optimize();
                SHAPES[a][x][z][1] = SHAPES[a][x][z][1].optimize();
            }
        }
    }

    public RevolvingDoorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.Z).setValue(PX, 1).setValue(PZ, 1).setValue(PY, 0)
                .setValue(POWERED, false));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, PX, PZ, PY, POWERED);
    }

    public static BlockPos origin(BlockPos pos, BlockState state) {
        return pos.offset(1 - state.getValue(PX), -state.getValue(PY), 1 - state.getValue(PZ));
    }

    static List<BlockPos> cells(BlockPos origin) {
        List<BlockPos> out = new ArrayList<>();
        for (int y = 0; y < 2; y++) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) out.add(origin.offset(x, y, z));
        return out;
    }

    // ---- shape --------------------------------------------------------------------------------

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPES[state.getValue(AXIS) == Direction.Axis.X ? 0 : 1][state.getValue(PX)][state.getValue(PZ)][state.getValue(PY)];
    }

    @Override
    protected VoxelShape getInteractionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return getShape(state, level, pos, CollisionContext.empty());
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return Shapes.empty();
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return type == PathComputationType.LAND && state.getValue(PY) == 0
                && getShape(state, null, BlockPos.ZERO, CollisionContext.empty()).isEmpty();
    }

    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    // ---- placing and breaking -----------------------------------------------------------------

    /** The block you click becomes the middle of the near side; the door extends away from you. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction look = ctx.getHorizontalDirection();
        BlockPos origin = ctx.getClickedPos().relative(look);
        Level level = ctx.getLevel();
        for (BlockPos p : cells(origin)) {
            if (p.getY() >= level.getMaxBuildHeight()) return null;
            BlockState there = level.getBlockState(p);
            if (!(p.equals(ctx.getClickedPos()) ? there.canBeReplaced(ctx) : there.canBeReplaced())) return null;
        }
        BlockPos rel = ctx.getClickedPos().subtract(origin);
        return defaultBlockState().setValue(AXIS, look.getAxis()).setValue(PX, rel.getX() + 1).setValue(PZ, rel.getZ() + 1).setValue(PY, 0);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        BlockPos origin = origin(pos, state);
        for (BlockPos p : cells(origin)) {
            if (p.equals(pos)) continue;
            BlockPos rel = p.subtract(origin);
            level.setBlock(p, state.setValue(PX, rel.getX() + 1).setValue(PZ, rel.getZ() + 1).setValue(PY, rel.getY()), Block.UPDATE_ALL);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!newState.is(this)) {
            BlockPos origin = origin(pos, state);
            for (BlockPos p : cells(origin)) {
                if (p.equals(pos)) continue;
                BlockState other = level.getBlockState(p);
                if (other.is(this) && origin(p, other).equals(origin)) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                }
            }
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        if (level.isClientSide || block == this) return;
        BlockPos origin = origin(pos, state);
        boolean powered = false;
        for (BlockPos p : cells(origin)) powered |= level.hasNeighborSignal(p);
        if (powered == state.getValue(POWERED)) return;
        for (BlockPos p : cells(origin)) {
            BlockState s = level.getBlockState(p);
            if (s.is(this)) level.setBlock(p, s.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
        }
    }

    // ---- block entity (middle bottom block) ---------------------------------------------------

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PX) == 1 && state.getValue(PZ) == 1 && state.getValue(PY) == 0 ? new RevolvingDoorBlockEntity(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, FacilityRegistry.REVOLVING_DOOR_BE.get(),
                level.isClientSide ? RevolvingDoorBlockEntity::clientTick : RevolvingDoorBlockEntity::serverTick);
    }
}
