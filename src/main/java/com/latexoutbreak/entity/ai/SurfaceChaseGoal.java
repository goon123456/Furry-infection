package com.latexoutbreak.entity.ai;

import java.util.EnumSet;
import java.util.function.Supplier;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;

/**
 * For the sea creatures. Left to themselves they sink and walk the bottom, which strands them in any pool they
 * can't walk out of. While their prey is out of the water they swim at the surface instead, like a land animal,
 * so they can cross water and climb out after it.
 */
public class SurfaceChaseGoal extends Goal {
    private final Mob mob;
    /** Looked up late: goals are registered before the creature's own navigation fields exist. */
    private final Supplier<GroundPathNavigation> navigation;

    public SurfaceChaseGoal(Mob mob, Supplier<GroundPathNavigation> navigation) {
        this.mob = mob;
        this.navigation = navigation;
        setFlags(EnumSet.noneOf(Flag.class)); // runs alongside whatever is doing the chasing
    }

    /** Runs for the whole chase, wet or dry, so the route is planned across the surface from the start. */
    @Override
    public boolean canUse() {
        LivingEntity target = mob.getTarget();
        return target != null && target.isAlive() && !target.isInWater();
    }

    @Override
    public void start() {
        navigation.get().setCanFloat(true);
        mob.getNavigation().recomputePath();
    }

    @Override
    public void stop() {
        navigation.get().setCanFloat(false);
        mob.getNavigation().recomputePath();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (mob.isInWater() && mob.getFluidHeight(FluidTags.WATER) > mob.getFluidJumpThreshold() && mob.getRandom().nextFloat() < 0.8f) {
            mob.getJumpControl().jump();
        }
    }
}
