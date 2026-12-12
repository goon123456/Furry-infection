package com.latexoutbreak.facility;

import com.latexoutbreak.entity.LatexBeast;
import com.latexoutbreak.infection.Infection;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * A ventilation duct. It's solid for people, but goo creatures and transformed players can squeeze through it (they
 * can still stand on top of it). Players squeeze in by sneaking into a vent; creatures squeeze in when they can't
 * otherwise reach their prey.
 */
public class VentBlock extends Block {
    public static final MapCodec<VentBlock> CODEC = simpleCodec(VentBlock::new);

    public VentBlock(Properties properties) {
        super(properties);
    }

    @Override protected MapCodec<? extends Block> codec() { return CODEC; }

    /** Who fits through vents. */
    public static boolean canSqueeze(@Nullable Entity entity) {
        if (entity instanceof LatexBeast || entity instanceof com.latexoutbreak.gas.GasCloud) return true;
        return entity instanceof Player p && Infection.beastStrain(p) != null;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        if (ctx instanceof EntityCollisionContext ec && canSqueeze(ec.getEntity()) && !ctx.isAbove(Shapes.block(), pos, false)) {
            return Shapes.empty();
        }
        return Shapes.block();
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return Shapes.empty();
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0f;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    /**
     * Path types are cached per world, not per mob, so vents report a type that ordinary mobs refuse to walk
     * (an unpassable rail) and that goo creatures are told is fine (see AbstractLatexBeast).
     */
    @Override
    public @Nullable PathType getBlockPathType(BlockState state, BlockGetter level, BlockPos pos, @Nullable Mob mob) {
        return PathType.UNPASSABLE_RAIL;
    }
}
