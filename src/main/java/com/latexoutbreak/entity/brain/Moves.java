package com.latexoutbreak.entity.brain;

import com.latexoutbreak.anim.BeastAction;
import com.latexoutbreak.anim.BeastActions;
import com.latexoutbreak.entity.AbstractLatexBeast;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * How a goo creature gets from here to there. Minecraft's pathfinder plans the walking; this adds what it can't do:
 * opening doors on the way, leaping gaps the route can't cross, diving after something under water and coming up
 * for air.
 */
public final class Moves {
    private final AbstractLatexBeast mob;
    private final boolean flies;

    private @Nullable Vec3 dest;
    private int repath;
    private boolean reachable = true;
    private int lastAsked = -100;
    private int blockedFor;

    private int leaping, leapCooldown;
    private double maxGap = 3;

    private @Nullable Vec3 diveTo;
    private int diveTicks;
    private boolean surfacing;

    Moves(AbstractLatexBeast mob) {
        this.mob = mob;
        this.flies = mob.getNavigation() instanceof FlyingPathNavigation;
    }

    /** The widest gap, in blocks, this creature will try to jump. */
    void setMaxGap(double blocks) { this.maxGap = blocks; }

    /**
     * Heads for a point. Call it every tick you still want to go there: it only re-plans the route when the point
     * has moved or the old route has gone stale. Returns false if no route was found at all.
     */
    public boolean goTo(Vec3 p, double speed) {
        lastAsked = mob.tickCount;
        if (leaping > 0) return true;
        PathNavigation nav = mob.getNavigation();
        double far = mob.position().distanceTo(p);
        double slack = 0.6 + far * 0.06; // a far-off goal can drift further before it's worth planning again
        boolean same = dest != null && dest.distanceToSqr(p) < slack * slack;
        if (same && --repath > 0) {
            if (!nav.isDone()) nav.setSpeedModifier(speed);
            return true;
        }
        dest = p;
        Path path = nav.createPath(p.x, p.y, p.z, 0);
        reachable = path != null && path.canReach();
        repath = reachable ? 5 + mob.getRandom().nextInt(6) + (far > 20 ? 10 : 0) : 12 + mob.getRandom().nextInt(8);
        if (path == null) {
            if (!flies && !mob.onGround() && !mob.isInWater() && !mob.isInLava()) {
                repath = 0; // in mid-air nothing can be planned: ask again when it lands
                return true;
            }
            return false;
        }
        nav.moveTo(path, speed);
        return true;
    }

    public void stop() {
        dest = null;
        repath = 0;
        mob.getNavigation().stop();
    }

    /** Where it's currently trying to get to, if anywhere. */
    public @Nullable Vec3 dest() {
        return mob.tickCount - lastAsked <= 5 ? dest : null;
    }

    /** False when the last route planned stops short of where it wanted to go. */
    public boolean reachable() { return reachable; }

    /** How long it has been standing at the end of a route that doesn't get there. */
    public int blockedFor() { return blockedFor; }

    public boolean arrived() { return mob.getNavigation().isDone(); }

    public boolean near(Vec3 p, double within) {
        return mob.position().distanceToSqr(p) <= within * within;
    }

    /** Mid-leap: leave the steering alone. */
    public boolean busy() { return leaping > 0; }

    /** Swim down towards a point this tick (when in water, with breath to spare). */
    public void dive(Vec3 point) {
        diveTo = point;
        diveTicks = 3;
    }

    public boolean surfacing() { return surfacing; }

    public void face(Vec3 p) {
        mob.getLookControl().setLookAt(p.x, p.y, p.z, 30f, 30f);
    }

    void tick() {
        if (leaping > 0 && (--leaping == 0 || (leaping < 12 && mob.onGround()))) leaping = 0;
        if (leapCooldown > 0) leapCooldown--;
        swim();
        if (flies) return;
        openDoors();
        boolean wants = mob.tickCount - lastAsked <= 2 && dest != null;
        if (wants && !reachable && mob.getNavigation().isDone() && !near(dest, 1.5)) {
            blockedFor++;
            if (blockedFor > 4 && blockedFor % 8 == 5) tryLeap(dest);
        } else {
            blockedFor = 0;
        }
    }

    // ---- water --------------------------------------------------------------------------------

    private void swim() {
        boolean wet = mob.isInWater() && mob.getFluidHeight(FluidTags.WATER) > mob.getFluidJumpThreshold();
        if (!wet && !mob.isInLava()) {
            surfacing = false;
            return;
        }
        if (mob.aquatic() && !mob.isInLava()) return; // swims properly: see SeaMoveControl
        int air = mob.getAirSupply();
        if (air < 70) surfacing = true;
        else if (air > mob.getMaxAirSupply() * 0.7) surfacing = false;
        if (wet && !surfacing && diveTo != null && diveTicks-- > 0) {
            Vec3 to = diveTo.subtract(mob.position());
            double len = to.length();
            if (len > 0.3) {
                mob.setDeltaMovement(mob.getDeltaMovement().add(to.scale(0.034 / len)));
                float yaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90f;
                mob.setYRot(Mth.approachDegrees(mob.getYRot(), yaw, 20f));
                mob.yBodyRot = mob.getYRot();
            }
            mob.getNavigation().stop();
            repath = 0;
            return;
        }
        // otherwise keep its head above water
        if (mob.getRandom().nextFloat() < 0.8f) mob.getJumpControl().jump();
    }

    // ---- doors --------------------------------------------------------------------------------

    /** Wooden doors on the route are just pushed open. Iron ones, and the facility's, are another matter. */
    private void openDoors() {
        Path path = mob.getNavigation().getPath();
        if (path == null || path.isDone()) return;
        Level level = mob.level();
        int next = path.getNextNodeIndex();
        for (int i = Math.max(0, next - 1); i < Math.min(path.getNodeCount(), next + 2); i++) {
            Node node = path.getNode(i);
            if (mob.distanceToSqr(node.x + 0.5, node.y, node.z + 0.5) > 4.0) continue;
            BlockPos pos = new BlockPos(node.x, node.y, node.z);
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof DoorBlock door) || !DoorBlock.isWoodenDoor(state)) continue;
            if (!door.isOpen(state)) {
                door.setOpen(mob, level, state, pos, true);
                mob.swing(InteractionHand.MAIN_HAND);
                state = level.getBlockState(pos);
            }
            squeezePast(pos, state);
        }
    }

    /**
     * An open door still takes up a strip of its doorway. That leaves the broad creatures a hair's width to spare,
     * and walking at the middle of the block they catch on the door's edge, so they sidle over to the clear side.
     */
    private void squeezePast(BlockPos pos, BlockState state) {
        if (mob.getBbWidth() < 0.62f) return;
        VoxelShape shape = state.getCollisionShape(mob.level(), pos);
        if (shape.isEmpty()) return;
        AABB leaf = shape.bounds();
        Vec3 v = mob.getDeltaMovement();
        if (leaf.getXsize() < 0.5) {
            double clear = pos.getX() + (leaf.minX < 0.5 ? (leaf.maxX + 1) / 2 : leaf.minX / 2);
            mob.setDeltaMovement(v.x + Mth.clamp((clear - mob.getX()) * 0.4, -0.08, 0.08), v.y, v.z);
        } else if (leaf.getZsize() < 0.5) {
            double clear = pos.getZ() + (leaf.minZ < 0.5 ? (leaf.maxZ + 1) / 2 : leaf.minZ / 2);
            mob.setDeltaMovement(v.x, v.y, v.z + Mth.clamp((clear - mob.getZ()) * 0.4, -0.08, 0.08));
        }
    }

    // ---- leaping gaps -------------------------------------------------------------------------

    private static boolean isGap(PathType type) {
        return type == PathType.OPEN || type == PathType.LAVA || type == PathType.DAMAGE_FIRE || type == PathType.DANGER_FIRE
                || type == PathType.DAMAGE_OTHER || type == PathType.DANGER_OTHER || type == PathType.POWDER_SNOW
                || type == PathType.DANGER_POWDER_SNOW;
    }

    /**
     * The route stops at an edge and what it wants is on the other side: look for somewhere to land straight across
     * and jump for it. Only firm, safe ground counts as a landing.
     */
    public boolean tryLeap(Vec3 toward) {
        if (flies || leapCooldown > 0 || leaping > 0 || !mob.onGround() || mob.isInWater() || mob.isSqueezing() || mob.isDucking()) return false;
        Vec3 from = mob.position();
        Vec3 flat = new Vec3(toward.x - from.x, 0, toward.z - from.z);
        double total = flat.length();
        if (total < 1.5) return false;
        Vec3 dir = flat.scale(1 / total);
        Vec3 square = Math.abs(dir.x) > Math.abs(dir.z) ? new Vec3(Math.signum(dir.x), 0, 0) : new Vec3(0, 0, Math.signum(dir.z));
        leapCooldown = 12;
        return leapAlong(dir, total) || leapAlong(square, total);
    }

    private boolean leapAlong(Vec3 dir, double total) {
        Vec3 from = mob.position();
        BlockPos feet = mob.blockPosition();
        boolean overGap = false;
        BlockPos last = feet;
        for (double dist = 0.5; dist <= Math.min(maxGap + 1.8, total + 0.6); dist += 0.25) {
            BlockPos cell = BlockPos.containing(from.x + dir.x * dist, from.y + 0.01, from.z + dir.z * dist);
            if (cell.equals(last)) continue;
            last = cell;
            PathType here = WalkNodeEvaluator.getPathTypeStatic(mob, cell);
            if (!overGap) {
                if (isGap(here)) {
                    if (dist > 1.6) return false; // not at the edge yet
                    overGap = true;
                } else if (here == PathType.BLOCKED) {
                    return false;
                }
                continue;
            }
            for (int dy : new int[]{0, 1, -1, -2}) {
                BlockPos land = cell.above(dy);
                if (WalkNodeEvaluator.getPathTypeStatic(mob, land) != PathType.WALKABLE) continue;
                Vec3 target = Vec3.atBottomCenterOf(land);
                if (!clearArc(from, target)) continue;
                launch(target, dy);
                return true;
            }
            if (here == PathType.BLOCKED) return false;
        }
        return false;
    }

    /** Is there room for its body along the jump? */
    private boolean clearArc(Vec3 from, Vec3 to) {
        AABB box = mob.getBoundingBox();
        for (int i = 1; i <= 6; i++) {
            double t = i / 7.0;
            double rise = 4 * 1.15 * t * (1 - t) + (to.y - from.y) * t;
            if (!mob.level().noCollision(mob, box.move((to.x - from.x) * t, rise, (to.z - from.z) * t))) return false;
        }
        return true;
    }

    private void launch(Vec3 target, int dy) {
        double dx = target.x - mob.getX(), dz = target.z - mob.getZ();
        // How far one block-per-tick of launch speed carries by the time it comes back down to the landing's height.
        // The first tick still counts as on the ground, so the floor's friction takes its cut of the speed once;
        // after that only the air slows it.
        double airTicks = dy > 0 ? 10.3 : dy == 0 ? 11 : dy == -1 ? 12.5 : 14;
        float grip = mob.level().getBlockState(mob.getBlockPosBelowThatAffectsMyMovement()).getFriction(mob.level(), mob.getBlockPosBelowThatAffectsMyMovement(), mob) * 0.91f;
        double carry = 1 + grip * (1 - Math.pow(0.91, airTicks)) / 0.09;
        mob.getNavigation().stop();
        repath = 0;
        mob.setDeltaMovement(dx / carry, dy > 0 ? 0.52 : 0.42, dz / carry);
        mob.hasImpulse = true;
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90f;
        mob.setYRot(yaw);
        mob.yBodyRot = yaw;
        mob.yHeadRot = yaw;
        leaping = 18;
        leapCooldown = 40;
        BeastActions.play(mob, BeastAction.LUNGE);
    }
}
