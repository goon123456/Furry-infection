package com.latexoutbreak.gas;

import com.latexoutbreak.ModSounds;
import com.latexoutbreak.infection.Strain;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A lab pipe that carries goo. The burst version leaks goo gas every few seconds (a redstone signal closes its valve
 * and stops the leak).
 */
public class GooPipeBlock extends RotatedPillarBlock {
    private static final VoxelShape X = Block.box(0, 4, 4, 16, 12, 12);
    private static final VoxelShape Y = Block.box(4, 0, 4, 12, 16, 12);
    private static final VoxelShape Z = Block.box(4, 4, 0, 12, 12, 16);
    private final boolean burst;

    public GooPipeBlock(boolean burst, Properties properties) {
        super(properties);
        this.burst = burst;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return switch (state.getValue(AXIS)) {
            case X -> X;
            case Y -> Y;
            case Z -> Z;
        };
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (burst && !level.isClientSide) level.scheduleTick(pos, this, 40);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!burst) return;
        level.scheduleTick(pos, this, 60 + random.nextInt(60));
        if (level.hasNeighborSignal(pos)) return;
        leak(level, pos, Strain.DARK, 1.2f, random);
    }

    /** Puffs gas out of a leaking block from its most open side. */
    static void leak(ServerLevel level, BlockPos pos, Strain strain, float amount, RandomSource random) {
        Direction out = Direction.UP;
        for (Direction d : Direction.allShuffled(random)) {
            if (level.getBlockState(pos.relative(d)).getCollisionShape(level, pos.relative(d)).isEmpty()) {
                out = d;
                break;
            }
        }
        BlockPos at = pos.relative(out);
        GasCloud.leak(level, at.getBottomCenter().add(0, 0.1, 0), strain, amount);
        level.playSound(null, pos, ModSounds.DOOR_HISS.get(), SoundSource.BLOCKS, 0.35f, 1.4f + random.nextFloat() * 0.3f);
        level.sendParticles(ParticleTypes.CLOUD, at.getX() + 0.5, at.getY() + 0.3, at.getZ() + 0.5, 4, 0.2, 0.1, 0.2, 0.02);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (burst && random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.DRIPPING_OBSIDIAN_TEAR, pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + 0.2,
                    pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0, 0, 0);
        }
    }
}
