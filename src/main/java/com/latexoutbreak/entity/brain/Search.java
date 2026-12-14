package com.latexoutbreak.entity.brain;

import com.latexoutbreak.entity.AbstractLatexBeast;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Looking for prey that got away. It starts where the prey was last seen, then works through the places nearby
 * that something could be hiding: behind corners, against walls, in the dark, further along the way the prey was
 * running. At each one it stops and looks around. A noise while it's searching sends it straight there.
 */
final class Search {
    private final BeastBrain brain;
    private final ArrayDeque<Vec3> spots = new ArrayDeque<>();
    private @Nullable Vec3 current;
    private int ticksLeft, looking, travel, rounds;

    Search(BeastBrain brain) {
        this.brain = brain;
    }

    void begin(Vec3 lastKnown, Vec3 heading, int ticks) {
        spots.clear();
        current = null;
        looking = 0;
        rounds = 0;
        ticksLeft = ticks;
        spots.add(lastKnown);
        spots.addAll(hidingPlaces(brain, lastKnown, heading, 4));
    }

    /** Something drew its attention: go there next. */
    void redirect(Vec3 where) {
        if (current != null && current.distanceToSqr(where) < 4) return;
        spots.addFirst(where);
        current = null;
        looking = 0;
        ticksLeft = Math.max(ticksLeft, 240);
    }

    /** Returns false once it has run out of time, or of places to look. */
    boolean tick() {
        if (--ticksLeft <= 0) return false;
        AbstractLatexBeast mob = brain.mob;
        if (looking > 0) {
            brain.lookAround(looking);
            if (--looking == 0) current = null;
            return true;
        }
        if (current == null) {
            if (spots.isEmpty()) {
                if (++rounds > 3) return false;
                spots.addAll(hidingPlaces(brain, mob.position(), Vec3.ZERO, 3)); // widen the search from here
                if (spots.isEmpty()) {
                    looking = 40;
                    return true;
                }
            }
            current = spots.poll();
            travel = 0;
        }
        boolean found = brain.moves.goTo(current, brain.style.searchSpeed());
        travel++;
        if (brain.moves.near(current, 1.8) || !found || travel > 240 || (travel > 20 && brain.moves.arrived())) {
            brain.moves.stop();
            looking = 30 + mob.getRandom().nextInt(30);
        }
        return true;
    }

    // ---- picking places -----------------------------------------------------------------------

    private record Scored(Vec3 pos, double score) { }

    /**
     * The most promising hiding places around a point: out of sight of it, tucked against walls, dark, and for
     * preference in the direction the prey was heading. Hunters also have a nose for it: places near where the
     * prey really is score a little higher, so a long hide in one spot isn't safe for ever.
     */
    static List<Vec3> hidingPlaces(BeastBrain brain, Vec3 center, Vec3 heading, int count) {
        AbstractLatexBeast mob = brain.mob;
        Level level = mob.level();
        RandomSource random = mob.getRandom();
        Vec3 flat = new Vec3(heading.x, 0, heading.z);
        boolean moving = flat.lengthSqr() > 0.0025;
        Vec3 dir = moving ? flat.normalize() : Vec3.ZERO;
        Vec3 middle = moving ? center.add(dir.scale(3)) : center;
        Vec3 eye = center.add(0, 1.5, 0);
        LivingEntity prey = brain.prey();

        List<Scored> found = new ArrayList<>();
        for (int i = 0; i < 44; i++) {
            double angle = random.nextDouble() * Math.PI * 2, radius = 3 + random.nextDouble() * 8;
            Vec3 spot = settle(mob, BlockPos.containing(middle.x + Math.cos(angle) * radius, center.y, middle.z + Math.sin(angle) * radius));
            if (spot == null) continue;
            BlockPos pos = BlockPos.containing(spot);
            double score = random.nextDouble() * 2;
            Vec3 head = spot.add(0, 1.2, 0);
            if (level.clip(new ClipContext(eye, head, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob)).getType() != HitResult.Type.MISS) score += 6;
            for (Direction side : Direction.Plane.HORIZONTAL) {
                if (level.getBlockState(pos.relative(side).above()).blocksMotion()) score += 1.5;
            }
            if (!level.canSeeSky(pos)) score += 1;
            score += (15 - level.getMaxLocalRawBrightness(pos)) / 15.0 * 2;
            if (moving) score += spot.subtract(center).normalize().dot(dir) * 3;
            if (prey != null) score += 5 * Math.max(0, 1 - prey.position().distanceTo(spot) / 6);
            found.add(new Scored(spot, score));
        }
        found.sort(Comparator.comparingDouble(Scored::score).reversed());
        List<Vec3> chosen = new ArrayList<>();
        for (Scored s : found) {
            if (chosen.size() >= count) break;
            if (chosen.stream().allMatch(c -> c.distanceToSqr(s.pos) >= 12)) chosen.add(s.pos);
        }
        // visit them in a sensible order: nearest first
        Vec3 from = mob.position();
        chosen.sort(Comparator.comparingDouble(from::distanceToSqr));
        return chosen;
    }

    /** Somewhere this creature could actually stand (or swim, or hover) at or near the given block. */
    static @Nullable Vec3 settle(AbstractLatexBeast mob, BlockPos around) {
        Level level = mob.level();
        boolean free = mob.getNavigation() instanceof FlyingPathNavigation || (mob.aquatic() && level.getFluidState(around).isSource());
        if (free) {
            Vec3 p = Vec3.atBottomCenterOf(around);
            return level.noCollision(mob, mob.getBoundingBox().move(p.subtract(mob.position()))) ? p : null;
        }
        for (int dy : new int[]{0, 1, -1, 2, -2, 3, -3}) {
            BlockPos pos = around.above(dy);
            if (!level.isLoaded(pos)) return null;
            PathType type = WalkNodeEvaluator.getPathTypeStatic(mob, pos);
            if (type == PathType.WALKABLE || (mob.aquatic() && type == PathType.WATER)) return Vec3.atBottomCenterOf(pos);
        }
        return null;
    }
}
