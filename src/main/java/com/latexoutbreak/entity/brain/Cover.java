package com.latexoutbreak.entity.brain;

import com.latexoutbreak.LatexConfig;
import com.latexoutbreak.entity.AbstractLatexBeast;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What a creature does about being shot at. Running straight at a gun gets it killed, so once bullets or arrows
 * start landing on it (or passing close) it stops charging:
 * <ul>
 *   <li>It looks for somewhere nearby the shooter can't see, preferably nearer its prey than it is now, and runs
 *       there.</li>
 *   <li>Behind cover it waits, low. When the shooting stops (a reload, a pause) or it loses patience it moves up:
 *       to the next cover closer in if there is some, otherwise straight at the shooter. It also moves if the
 *       shooter walks round and can see it again.</li>
 *   <li>With nowhere to hide it weaves from side to side as it closes in instead of coming in a straight line.</li>
 * </ul>
 * Up close it doesn't bother: inside ten blocks the quickest way to stop the shooting is to bite.
 */
final class Cover {
    private enum Phase { NONE, RUN, HOLD, RUSH }

    /** Inside this many blocks it just goes for the shooter. */
    private static final double CLOSE = 10;
    /** How far it will look for somewhere to hide. */
    private static final double REACH = 12;

    private final BeastBrain brain;
    private final AbstractLatexBeast mob;

    private @Nullable LivingEntity shooter;
    /** How shot-at it feels, 0 to 1: hits raise it a lot, near misses a little, and it fades with quiet. */
    private float pressure;
    private int lastShot = -10000;

    private Phase phase = Phase.NONE;
    private int phaseTicks;
    private @Nullable Vec3 spot;
    private int searchCooldown, patience, rushFor;
    private int weaveSide = 1, weaveTimer;

    Cover(BeastBrain brain) {
        this.brain = brain;
        this.mob = brain.mob;
    }

    boolean hiding() { return phase == Phase.HOLD; }
    boolean running() { return phase == Phase.RUN; }
    float pressure() { return pressure; }

    /** A shot from {@code by} hit it, or passed close enough to notice. */
    void shotAt(LivingEntity by, boolean hit) {
        if (!LatexConfig.USE_COVER.get() || !brain.style.usesCover(brain)) return;
        shooter = by;
        lastShot = mob.tickCount;
        pressure = Math.min(1, pressure + (hit ? 0.45f : 0.14f));
        if (!hit) return;
        if (phase == Phase.HOLD) {
            // this isn't cover any more
            leave(Phase.NONE);
            searchCooldown = 0;
        } else if (phase == Phase.RUSH && phaseTicks > 25 && mob.distanceToSqr(by) > 10 * 10) {
            leave(Phase.NONE); // caught in the open, still a long way out: think again
            searchCooldown = 0;
        }
    }

    void reset() {
        leave(Phase.NONE);
        spot = null;
    }

    private void leave(Phase next) {
        if (phase == Phase.HOLD) mob.setStalking(false);
        phase = next;
        phaseTicks = 0;
    }

    private void rush() {
        leave(Phase.RUSH);
        rushFor = 50 + mob.getRandom().nextInt(40);
        spot = null;
        pressure *= 0.6f;
    }

    /**
     * Runs once a tick of a chase. Returns true if it's dealing with being shot at this tick (running for cover or
     * waiting behind it), false to let the creature hunt as it normally would.
     */
    boolean tick(LivingEntity prey, boolean knows) {
        if (pressure > 0) pressure = Math.max(0, pressure - 0.004f);
        if (phase == Phase.NONE && pressure <= 0) return false;
        if (shooter != prey || !knows) {
            if (phase != Phase.NONE) reset();
            return false;
        }
        phaseTicks++;
        double dist = mob.distanceTo(prey);
        int quiet = mob.tickCount - lastShot;

        if (phase == Phase.RUSH) {
            if (phaseTicks > rushFor) leave(Phase.NONE);
            return false;
        }
        if (phase == Phase.NONE) {
            if (dist < CLOSE || quiet > 40 || pressure < 0.25f) return false;
            if (--searchCooldown > 0) return false;
            searchCooldown = 15;
            spot = find(prey, dist);
            if (spot == null) return false; // nowhere to hide: it weaves in instead (see weave)
            leave(Phase.RUN);
        }
        if (phase == Phase.RUN) {
            if (spot == null || dist < CLOSE - 2) {
                rush();
                return false;
            }
            if (phaseTicks % 10 == 0 && !hidden(spot, prey)) { // the shooter has moved: that's no good now
                leave(Phase.NONE);
                searchCooldown = 0;
                return false;
            }
            if (!brain.moves.goTo(spot, 1.35) || phaseTicks > 100) {
                leave(Phase.NONE);
                return false;
            }
            brain.keepTrack();
            if (brain.moves.near(spot, 0.9)) {
                leave(Phase.HOLD);
                patience = 80 + mob.getRandom().nextInt(70);
                brain.moves.stop();
            }
            return true;
        }
        // waiting behind cover, low, listening
        brain.moves.stop();
        mob.setStalking(true);
        brain.moves.face(prey.getEyePosition());
        brain.keepTrack();
        int lull = 24 + (mob.getId() & 7) * 2; // they don't all break at the same instant
        if (dist < CLOSE) {
            rush();
            return false;
        }
        // badly hurt, it stays put: it won't come out for a pause, only when it's waited a long time or you come to it
        boolean hurt = mob.getHealth() < mob.getMaxHealth() * 0.35f;
        if (quiet > lull && !hurt) {
            // the shooting's stopped (a reload, another target): move up, to the next cover in if there is some
            if (dist > CLOSE + 5 && bound(prey, dist - 3)) return true;
            rush();
            return false;
        }
        if (phaseTicks % 5 == 0 && prey.hasLineOfSight(mob)) {
            // walked round it
            if (quiet < 15) {
                leave(Phase.NONE);
                searchCooldown = 0;
            } else {
                rush();
            }
            return false;
        }
        if (phaseTicks > (hurt ? patience * 2 : patience)) {
            // tired of waiting: on to the next cover, closer in, or failing that just go
            if (!bound(prey, dist - 1.5)) {
                rush();
                return false;
            }
        }
        return true;
    }

    /** Sets off for cover that is at most {@code within} blocks from the prey. False if there isn't any worth the run. */
    private boolean bound(LivingEntity prey, double within) {
        Vec3 next = find(prey, within);
        if (next == null || next.distanceToSqr(mob.position()) < 6 || next.distanceTo(prey.position()) > within + 1) return false;
        spot = next;
        leave(Phase.RUN);
        return true;
    }

    /** Can the shooter's eyes reach a creature standing at {@code at}? Tested low on its body and at its head. */
    private boolean hidden(Vec3 at, LivingEntity from) {
        return hiddenFrom(at, from.getEyePosition());
    }

    private boolean hiddenFrom(Vec3 at, Vec3 eye) {
        double h = mob.getBbHeight();
        return blocked(eye, at.add(0, h * 0.85, 0)) && blocked(eye, at.add(0, h * 0.35, 0));
    }

    private boolean blocked(Vec3 from, Vec3 to) {
        return mob.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob)).getType() != HitResult.Type.MISS;
    }

    private record Scored(Vec3 pos, double score) { }

    /**
     * Somewhere within reach that the shooter can't see. Near is good, nearer the prey than {@code within} is
     * better, and somewhere that stays hidden if the shooter takes a step to either side is better still.
     */
    private @Nullable Vec3 find(LivingEntity prey, double within) {
        RandomSource random = mob.getRandom();
        Vec3 me = mob.position();
        Vec3 eye = prey.getEyePosition();
        Vec3 toMe = new Vec3(me.x - eye.x, 0, me.z - eye.z);
        Vec3 across = toMe.lengthSqr() < 1e-4 ? Vec3.ZERO : new Vec3(-toMe.z, 0, toMe.x).normalize().scale(1.5);
        List<Scored> found = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double r = 2 + random.nextDouble() * (REACH - 2);
            Vec3 s = Search.settle(mob, BlockPos.containing(me.x + Math.cos(angle) * r, me.y, me.z + Math.sin(angle) * r));
            if (s == null || Math.abs(s.y - me.y) > 3.5) continue;
            double toPrey = s.distanceTo(prey.position());
            if (toPrey < 4.5 || !hiddenFrom(s, eye)) continue;
            double score = s.distanceTo(me) + Math.max(0, toPrey - within) * 1.6 - Math.max(0, within - toPrey) * 0.8;
            if (!hiddenFrom(s, eye.add(across))) score += 2;
            if (!hiddenFrom(s, eye.subtract(across))) score += 2;
            found.add(new Scored(s, score));
        }
        found.sort(Comparator.comparingDouble(Scored::score));
        for (int i = 0; i < Math.min(3, found.size()); i++) {
            Vec3 s = found.get(i).pos;
            Path path = mob.getNavigation().createPath(s.x, s.y, s.z, 0);
            if (path != null && path.canReach() && path.getNodeCount() < 36) return s;
        }
        return null;
    }

    /**
     * Under fire in the open, a creature heading for {@code goal} doesn't run straight at it: it cuts from side to
     * side on the way in. Returns where to head for this tick.
     */
    Vec3 weave(LivingEntity prey, Vec3 goal) {
        if (pressure < 0.12f || shooter != prey || phase == Phase.RUN || phase == Phase.HOLD || mob.tickCount - lastShot > 60) return goal;
        Vec3 me = mob.position();
        Vec3 to = new Vec3(goal.x - me.x, 0, goal.z - me.z);
        double dist = to.length();
        if (dist < CLOSE) return goal;
        if (--weaveTimer <= 0) {
            weaveTimer = 12 + mob.getRandom().nextInt(12);
            weaveSide = -weaveSide;
        }
        Vec3 dir = to.scale(1 / dist);
        Vec3 point = me.add(dir.scale(6)).add(new Vec3(-dir.z, 0, dir.x).scale(3.2 * weaveSide));
        Vec3 s = Search.settle(mob, BlockPos.containing(point.x, me.y, point.z));
        return s == null ? goal : s;
    }
}
