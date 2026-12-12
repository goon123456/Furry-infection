package com.latexoutbreak.power;

import com.latexoutbreak.ModSounds;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.crafting.RecipeType;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Generator (burns fuel) or Backup Generator (a battery that charges from the mains and takes over when they fail).
 * Link it to breaker boxes with a Facility Linker. Use fuel on a generator to fill it, an empty hand to read it,
 * sneak with an empty hand to switch it on or off, and an iron ingot to fix it after a creature wrecks it.
 */
public class GeneratorBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty RUNNING = BooleanProperty.create("running");
    public static final BooleanProperty BROKEN = BooleanProperty.create("broken");
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 15, 16);

    private final boolean backup;
    private final MapCodec<GeneratorBlock> codec;

    public GeneratorBlock(boolean backup, Properties properties) {
        super(properties);
        this.backup = backup;
        this.codec = simpleCodec(p -> new GeneratorBlock(backup, p));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(RUNNING, false).setValue(BROKEN, false));
    }

    public boolean isBackup() { return backup; }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return codec; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, RUNNING, BROKEN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof GeneratorBlockEntity gen)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (state.getValue(BROKEN) && stack.is(Items.IRON_INGOT)) {
            if (!level.isClientSide) {
                gen.repair();
                stack.consume(1, player);
                level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.6f, 1.4f);
                player.displayClientMessage(Component.translatable("message.latexoutbreak.generator_fixed"), true);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        int burn = backup ? 0 : stack.getBurnTime(RecipeType.SMELTING);
        if (burn <= 0) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) {
            if (!gen.addFuel(burn)) {
                player.displayClientMessage(Component.translatable("message.latexoutbreak.generator_full"), true);
                return ItemInteractionResult.CONSUME;
            }
            ItemStack remainder = stack.getCraftingRemainingItem();
            stack.consume(1, player);
            if (!remainder.isEmpty() && !player.getInventory().add(remainder)) player.drop(remainder, false);
            level.playSound(null, pos, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 1f, 1f);
            player.displayClientMessage(gen.describe(), true);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof GeneratorBlockEntity gen) {
            if (player.isShiftKeyDown()) {
                gen.setOn(!gen.isOn());
                level.playSound(null, pos, ModSounds.POWER_SWITCH.get(), SoundSource.BLOCKS, 0.9f, gen.isOn() ? 1.1f : 0.85f);
            }
            player.displayClientMessage(gen.describe(), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        double x = pos.getX() + 0.5, y = pos.getY() + 1.0, z = pos.getZ() + 0.5;
        if (state.getValue(BROKEN)) {
            if (random.nextInt(3) == 0) level.addParticle(ParticleTypes.LARGE_SMOKE, x, y, z, 0, 0.05, 0);
            if (random.nextInt(4) == 0) {
                level.addParticle(ParticleTypes.ELECTRIC_SPARK, pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble(),
                        pos.getZ() + random.nextDouble(), random.nextGaussian() * 0.2, 0.1, random.nextGaussian() * 0.2);
            }
        } else if (state.getValue(RUNNING) && !backup && random.nextInt(2) == 0) {
            // exhaust stack sits towards the back
            Direction back = state.getValue(FACING).getOpposite();
            level.addParticle(ParticleTypes.SMOKE, x + back.getStepX() * 0.25, y + 0.1, z + back.getStepZ() * 0.25, 0, 0.06, 0);
        }
    }

    @Override public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new GeneratorBlockEntity(pos, state); }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, PowerRegistry.GENERATOR_BE.get(), GeneratorBlockEntity::serverTick);
    }

    /** A creature wrecked it. */
    public static void wreck(ServerLevel level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof GeneratorBlockEntity gen) gen.breakDown();
    }
}
