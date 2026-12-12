package com.latexoutbreak.research;

import com.latexoutbreak.infection.Infection;
import com.latexoutbreak.infection.Strain;
import com.latexoutbreak.lab.CentrifugeRecipes;
import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Study goo samples here. Use a creature drop (or a serum vial) on the table to study it; use it with an empty hand to
 * read your research notes.
 */
public class ResearchTableBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<ResearchTableBlock> CODEC = simpleCodec(ResearchTableBlock::new);
    private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 12, 0, 16, 16, 16), Block.box(1, 0, 1, 15, 12, 15));

    public ResearchTableBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        Strain strain = CentrifugeRecipes.sampleStrain(stack);
        if (strain == Strain.NONE) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        ServerPlayer sp = (ServerPlayer) player;
        if (Infection.isTransformed(sp)) {
            sp.displayClientMessage(Component.translatable("message.latexoutbreak.research.paws").withStyle(ChatFormatting.GRAY), true);
            return ItemInteractionResult.CONSUME;
        }
        if (!Research.study(sp, strain)) {
            sp.displayClientMessage(Component.translatable("message.latexoutbreak.research.already",
                    Infection.strainName(strain)).withStyle(ChatFormatting.GRAY), true);
            return ItemInteractionResult.CONSUME;
        }
        stack.consume(1, player);
        ServerLevel world = (ServerLevel) level;
        world.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.7f, 1.4f);
        world.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1f, 1f);
        world.sendParticles(Infection.particleFor(strain), pos.getX() + 0.5, pos.getY() + 1.15, pos.getZ() + 0.5, 12, 0.2, 0.1, 0.2, 0.01);
        world.sendParticles(ParticleTypes.ENCHANT, pos.getX() + 0.5, pos.getY() + 1.3, pos.getZ() + 0.5, 20, 0.3, 0.3, 0.3, 0.4);
        return ItemInteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            for (Component line : Research.report(player)) player.sendSystemMessage(line);
            if (Research.known(player) == 0) {
                player.sendSystemMessage(Component.translatable("message.latexoutbreak.research.hint").withStyle(ChatFormatting.GRAY));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
