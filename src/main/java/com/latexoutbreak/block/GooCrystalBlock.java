package com.latexoutbreak.block;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.ModSounds;
import com.latexoutbreak.entity.AbstractLatexBeast;
import com.latexoutbreak.entity.LatexBeast;
import com.latexoutbreak.infection.Infection;
import com.latexoutbreak.infection.Strain;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A glowing goo crystal cluster: what dark and white goo grow in their cave nests. Each one slowly swells
 * (age 0 to 3, glowing brighter) and then cracks open, hatching a juvenile beast of its strain that grows into an
 * adult. Crystals only grow in the dark, and stop hatching once a nest is crowded.
 */
public class GooCrystalBlock extends AmethystClusterBlock {
    public static final IntegerProperty AGE = BlockStateProperties.AGE_3;
    /** A nest stops hatching once this many beasts are around it. */
    private static final int CROWDED = 6;
    private final Strain strain;

    public GooCrystalBlock(Strain strain, Properties props) {
        super(7, 3, props);
        this.strain = strain;
        registerDefaultState(defaultBlockState().setValue(AGE, 0));
    }

    public Strain strain() { return strain; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(AGE);
    }

    public static int light(BlockState state) {
        return 4 + 3 * state.getValue(AGE);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) { return true; }

    @Override
    protected void randomTick(BlockState state, ServerLevel world, BlockPos pos, RandomSource random) {
        // crystals breathe out a little goo gas now and then
        if (random.nextInt(5) == 0 && world.getGameRules().getBoolean(LatexOutbreak.DO_GOO_SPREAD)
                && world.getEntitiesOfClass(com.latexoutbreak.gas.GasCloud.class, new AABB(pos).inflate(4)).isEmpty()) {
            com.latexoutbreak.gas.GasCloud.leak(world, pos.getBottomCenter().add(0, 0.2, 0), strain, 1.2f);
        }
        if (!world.getGameRules().getBoolean(LatexOutbreak.DO_GOO_SPREAD)) return;
        // Goo only grows away from daylight (its own glow doesn't count).
        if (world.getBrightness(LightLayer.SKY, pos) > 7) return;
        int age = state.getValue(AGE);
        if (age < 3) {
            if (random.nextInt(3) == 0) world.setBlock(pos, state.setValue(AGE, age + 1), Block.UPDATE_ALL);
        } else if (random.nextInt(2) == 0 && !crowded(world, pos)) {
            hatch(state, world, pos);
        }
    }

    private static boolean crowded(ServerLevel world, BlockPos pos) {
        return world.getEntitiesOfClass(Mob.class, new AABB(pos).inflate(12), m -> m instanceof LatexBeast).size() >= CROWDED;
    }

    /** Cracks the crystal open and lets out a juvenile beast. */
    public void hatch(BlockState state, ServerLevel world, BlockPos pos) {
        world.destroyBlock(pos, false);
        Direction facing = state.getValue(FACING);
        BlockPos spawnAt = pos;
        // Crystals on walls and ceilings drop their hatchling to the floor below.
        if (facing != Direction.UP) {
            for (int i = 0; i < 6 && world.getBlockState(spawnAt.below()).getCollisionShape(world, spawnAt.below()).isEmpty(); i++) {
                spawnAt = spawnAt.below();
            }
        }
        Mob mob = Infection.beastFor(strain).spawn(world, spawnAt, MobSpawnType.MOB_SUMMONED);
        if (mob instanceof AbstractLatexBeast beast) beast.setJuvenile(AbstractLatexBeast.GROW_UP_TICKS);
        if (mob != null) com.latexoutbreak.anim.BeastActions.play(mob, com.latexoutbreak.anim.BeastAction.HATCH);
        world.playSound(null, pos, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 1f, 0.6f);
        world.playSound(null, pos, ModSounds.TRANSFORM.get(), SoundSource.HOSTILE, 0.8f, 1.5f);
        Vec3 c = Vec3.atCenterOf(pos);
        world.sendParticles(Infection.particleFor(strain), c.x, c.y, c.z, 30, 0.3, 0.3, 0.3, 0.05);
    }

    @Override
    public void animateTick(BlockState state, Level world, BlockPos pos, RandomSource random) {
        if (random.nextInt(8 - 2 * state.getValue(AGE)) != 0) return;
        Vec3 c = Vec3.atCenterOf(pos);
        world.addParticle(new DustParticleOptions(Vec3.fromRGB24(strain == Strain.WHITE ? 0xc8fff0 : 0x9a6cff).toVector3f(), 0.8f),
                c.x + (random.nextDouble() - 0.5) * 0.7, c.y + (random.nextDouble() - 0.5) * 0.7, c.z + (random.nextDouble() - 0.5) * 0.7,
                0, 0.02, 0);
    }
}
