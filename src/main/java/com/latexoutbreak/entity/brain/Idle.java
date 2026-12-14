package com.latexoutbreak.entity.brain;

import com.latexoutbreak.block.GooCrystalBlock;
import com.latexoutbreak.block.ModBlocks;
import com.latexoutbreak.entity.AbstractLatexBeast;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.util.AirAndWaterRandomPos;
import net.minecraft.world.entity.ai.util.HoverRandomPos;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What a goo creature does with nobody to hunt. Three habits:
 * <ul>
 *   <li><b>Patrol</b>: it walks a circuit of a few points, stopping at each to look around, and every so often
 *       moves the circuit on.</li>
 *   <li><b>Ambush</b>: it finds a dark corner or a spot beside a doorway, faces the open, crouches and waits.</li>
 *   <li><b>Guard</b>: one that lives by a nest of its strain's crystals stays close, circles it, watches harder
 *       and comes back after a chase.</li>
 * </ul>
 */
public final class Idle {
    public enum Mode { PATROL, AMBUSH, GUARD }

    private static final int NEST_RANGE = 10;

    private final BeastBrain brain;
    private final AbstractLatexBeast mob;
    private final boolean flies;

    private @Nullable Mode mode;
    private int modeTicks;
    private @Nullable Mode forced;

    private @Nullable BlockPos nest;
    private int nestScan;

    private final List<Vec3> route = new ArrayList<>();
    private int leg, laps, pause, travel;

    private @Nullable Vec3 spot;
    private boolean lurking;
    private int lurkTicks, misses;
    private @Nullable Vec3 watch;

    Idle(BeastBrain brain) {
        this.brain = brain;
        this.mob = brain.mob;
        this.flies = mob.getNavigation() instanceof FlyingPathNavigation;
        this.nestScan = 20 + mob.getRandom().nextInt(60);
    }

    public @Nullable Mode mode() { return mode; }
    public @Nullable BlockPos nest() { return nest; }
    public boolean guarding() { return mode == Mode.GUARD; }
    /** Settled in an ambush spot, waiting. */
    public boolean lurking() { return lurking; }

    /** Makes it keep to one habit (spawn code, commands and tests). Null lets it choose again. */
    public void force(@Nullable Mode mode) {
        forced = mode;
        this.mode = null;
    }

    /** Settle down to wait right where it stands. */
    public void lurkHere() {
        interrupt();
        mode = Mode.AMBUSH;
        modeTicks = 2400;
        spot = mob.position();
    }

    /** Something came up: get up from where it was lying in wait. */
    void interrupt() {
        if (lurking) brain.style.stopLurking(brain);
        lurking = false;
        mob.setStalking(false);
        pause = 0;
        spot = null;
        watch = null;
    }

    void tick() {
        if (--nestScan <= 0) {
            nestScan = 200 + mob.getRandom().nextInt(100);
            nest = findNest();
        }
        if (mode == null || --modeTicks <= 0 || (forced == null && (mode == Mode.GUARD) != (nest != null))) choose();
        switch (mode) {
            case PATROL -> patrol(null);
            case GUARD -> patrol(nest);
            case AMBUSH -> ambush();
        }
    }

    private void choose() {
        interrupt();
        route.clear();
        RandomSource random = mob.getRandom();
        if (forced != null) mode = forced;
        else if (nest != null) mode = Mode.GUARD;
        else mode = random.nextFloat() < brain.style.ambushChance() ? Mode.AMBUSH : Mode.PATROL;
        modeTicks = 1200 + random.nextInt(1800);
    }

    // ---- nests --------------------------------------------------------------------------------

    /** The nearest crystal of its own strain, if it lives by one. */
    private @Nullable BlockPos findNest() {
        if (nest != null && mob.level().getBlockState(nest).getBlock() instanceof GooCrystalBlock && nest.closerToCenterThan(mob.position(), NEST_RANGE * 2)) return nest;
        Level level = mob.level();
        var crystal = ModBlocks.crystalFor(mob.strain());
        BlockPos at = mob.blockPosition();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-NEST_RANGE, -4, -NEST_RANGE), at.offset(NEST_RANGE, 4, NEST_RANGE))) {
            if (level.getBlockState(p).getBlock() != crystal) continue;
            double d = p.distSqr(at);
            if (d < bestDist) {
                bestDist = d;
                best = p.immutable();
            }
        }
        return best;
    }

    // ---- patrolling and guarding --------------------------------------------------------------

    /** A random place it could go, a little way off. */
    @Nullable Vec3 wander(int radius) {
        if (flies) {
            Vec3 view = mob.getViewVector(0);
            Vec3 p = HoverRandomPos.getPos(mob, radius, 6, view.x, view.z, Mth.HALF_PI, 3, 1);
            return p != null ? p : AirAndWaterRandomPos.getPos(mob, radius, 4, -2, view.x, view.z, Mth.HALF_PI);
        }
        if (mob.aquatic() && mob.isInWater()) {
            // the water is home: look hard for somewhere else in it before ever thinking of the shore
            for (int r = radius; r >= 3; r /= 2) {
                Vec3 p = BehaviorUtils.getRandomSwimmablePos(mob, r, 4);
                if (p != null) return p;
            }
            return null;
        }
        Vec3 p = LandRandomPos.getPos(mob, radius, 5);
        if (p == null || !mob.aquatic()) return p;
        // sea strains ashore drift back towards the water
        for (int i = 0; i < 6; i++) {
            Vec3 q = LandRandomPos.getPos(mob, 16, 6);
            if (q != null && mob.level().getFluidState(BlockPos.containing(q)).isSource()) return q;
        }
        return p;
    }

    private void patrol(@Nullable BlockPos around) {
        RandomSource random = mob.getRandom();
        if (pause > 0) {
            brain.lookAround(pause);
            pause--;
            return;
        }
        if (route.isEmpty()) {
            Vec3 center = around == null ? null : Vec3.atBottomCenterOf(around);
            int radius = around == null ? 13 : 7;
            if (center != null && !center.closerThan(mob.position(), 9)) {
                // strayed from the nest: head back first
                Vec3 back = LandRandomPos.getPosTowards(mob, 10, 5, center);
                if (back != null) route.add(back);
            }
            for (int i = 0; i < 12 && route.size() < 3 + random.nextInt(2); i++) {
                Vec3 p = wander(radius);
                if (p == null || (center != null && !center.closerThan(p, 9))) continue;
                if (route.stream().allMatch(r -> r.distanceToSqr(p) > 9)) route.add(p);
            }
            leg = 0;
            laps = 0;
            travel = 0;
            if (route.isEmpty()) {
                pause = 60;
                return;
            }
        }
        Vec3 goal = route.get(leg);
        boolean found = brain.moves.goTo(goal, brain.style.patrolSpeed());
        if (brain.moves.near(goal, 1.6) || !found || ++travel > 400 || (travel > 30 && brain.moves.arrived())) {
            brain.moves.stop();
            travel = 0;
            pause = 40 + random.nextInt(around == null ? 80 : 160);
            if (++leg >= route.size()) {
                leg = 0;
                if (++laps >= 2) route.clear(); // move the circuit on
            }
        }
    }

    // ---- ambush -------------------------------------------------------------------------------

    private void ambush() {
        if (lurking) {
            if (--lurkTicks <= 0 || !brain.style.keepLurking(brain)) {
                choose();
                return;
            }
            mob.getNavigation().stop();
            if (watch != null) brain.moves.face(watch); // keep its eyes on the way in
            return;
        }
        if (spot == null) {
            spot = ambushSpot();
            travel = 0;
            if (spot == null) {
                mode = Mode.PATROL;
                return;
            }
        }
        boolean found = brain.moves.goTo(spot, brain.style.patrolSpeed());
        if (!found && !brain.moves.near(spot, 1.3)) {
            // can't get there: think of somewhere else, and after a few tries just walk the rounds instead
            spot = null;
            if (++misses > 3) {
                misses = 0;
                mode = Mode.PATROL;
            }
            return;
        }
        if (brain.moves.near(spot, 0.8) || (++travel > 30 && brain.moves.arrived()) || travel > 400) {
            misses = 0;
            brain.moves.stop();
            faceTheOpen();
            lurking = true;
            lurkTicks = 600 + mob.getRandom().nextInt(1200);
            mob.setStalking(true);
            brain.style.startLurking(brain);
        }
    }

    /** Somewhere dark with its back to something, for preference by a doorway that people will walk through. */
    private @Nullable Vec3 ambushSpot() {
        Level level = mob.level();
        Vec3 best = null;
        double bestScore = -1;
        for (int i = 0; i < 18; i++) {
            Vec3 p = wander(11);
            if (p == null) continue;
            BlockPos pos = BlockPos.containing(p);
            if (!flies && !(mob.aquatic() && mob.isInWater())) {
                // put its back against something if there's anything close by
                BlockPos hugged = againstAWall(pos);
                if (hugged != null) {
                    pos = hugged;
                    p = Vec3.atBottomCenterOf(pos);
                }
            }
            double score = mob.getRandom().nextDouble() * 2 + (15 - level.getMaxLocalRawBrightness(pos)) / 15.0 * 4;
            int walls = 0;
            for (Direction side : Direction.Plane.HORIZONTAL) {
                if (level.getBlockState(pos.relative(side).above()).blocksMotion()) walls++;
            }
            if (walls == 4) continue;
            score += walls * 2;
            for (BlockPos near : BlockPos.betweenClosed(pos.offset(-3, 0, -3), pos.offset(3, 1, 3))) {
                if (level.getBlockState(near).getBlock() instanceof DoorBlock) {
                    score += 4;
                    break;
                }
            }
            score += brain.style.ambushBonus(brain, pos);
            if (score > bestScore) {
                bestScore = score;
                best = p;
            }
        }
        return best;
    }

    /** The nearest standing room next to a wall within a few blocks of {@code pos} in a straight line, if any. */
    private @Nullable BlockPos againstAWall(BlockPos pos) {
        Level level = mob.level();
        BlockPos best = null;
        int bestSteps = 6;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos.MutableBlockPos at = pos.mutable();
            for (int steps = 0; steps < bestSteps; steps++) {
                BlockPos next = at.relative(side);
                if (level.getBlockState(next.above()).blocksMotion()) {
                    best = at.immutable();
                    bestSteps = steps;
                    break;
                }
                // only slide along level, open floor
                if (level.getBlockState(next).blocksMotion() || !level.getBlockState(next.below()).blocksMotion()) break;
                at.set(next);
            }
        }
        return best;
    }

    /** Turns towards the longest clear view, so it's watching the way prey would come. */
    private void faceTheOpen() {
        Level level = mob.level();
        Vec3 eye = mob.getEyePosition();
        float bestYaw = mob.getYRot();
        double bestLen = -1;
        for (int i = 0; i < 8; i++) {
            float yaw = i * 45f;
            Vec3 end = eye.add(Vec3.directionFromRotation(0, yaw).scale(10));
            double len = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob)).getLocation().distanceTo(eye);
            if (len > bestLen) {
                bestLen = len;
                bestYaw = yaw;
            }
        }
        mob.setYRot(bestYaw);
        mob.setYBodyRot(bestYaw);
        mob.setYHeadRot(bestYaw);
        watch = eye.add(Vec3.directionFromRotation(0, bestYaw).scale(8));
    }
}
