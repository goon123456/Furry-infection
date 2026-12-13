package com.latexoutbreak.entity.ai;

import com.latexoutbreak.ModSounds;
import com.latexoutbreak.facility.BigDoorBlock;
import com.latexoutbreak.facility.LinkableDoor;
import com.latexoutbreak.facility.SlidingDoorBlock;
import com.latexoutbreak.power.Power;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/**
 * A goo creature chasing something on the other side of a shut door that has lost its power forces the door open:
 * it claws at the seam for a few seconds, then wrenches it apart. Powered doors hold, locked or not.
 */
public class PryDoorGoal extends Goal {
    public static final int PRY_TICKS = 60;
    private final PathfinderMob mob;
    private @Nullable BlockPos door;
    private int prying;
    private int time;
    private int cooldown;

    public PryDoorGoal(PathfinderMob mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (--cooldown > 0) return false;
        cooldown = 10;
        LivingEntity target = mob.getTarget();
        if (target == null || !target.isAlive() || !(mob.level() instanceof ServerLevel)) return false;
        door = find(target);
        return door != null;
    }

    /** The nearest shut, powerless door within a few blocks that stands between the creature and its target. */
    private @Nullable BlockPos find(LivingEntity target) {
        Level level = mob.level();
        Vec3 me = mob.position();
        Vec3 toTarget = target.position().subtract(me);
        double targetDist = toTarget.length();
        BlockPos at = mob.blockPosition();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-3, -1, -3), at.offset(3, 2, 3))) {
            BlockState s = level.getBlockState(p);
            if (!pryable(level, p, s)) continue;
            Vec3 c = Vec3.atCenterOf(p);
            Vec3 toDoor = c.subtract(me);
            double d = toDoor.length();
            if (d >= targetDist + 0.5 || toDoor.dot(toTarget) <= 0) continue;
            if (d < bestDist) {
                bestDist = d;
                best = p.immutable();
            }
        }
        return best;
    }

    public static boolean pryable(Level level, BlockPos p, BlockState s) {
        boolean shut;
        if (s.getBlock() instanceof SlidingDoorBlock) shut = !s.getValue(SlidingDoorBlock.OPEN);
        else if (s.getBlock() instanceof BigDoorBlock) shut = !s.getValue(BigDoorBlock.OPEN);
        else if (s.getBlock() instanceof LinkableDoor d) shut = !d.isDoorOpen(s);
        else return false;
        return shut && !Power.isPowered(level, p);
    }

    @Override
    public void start() {
        prying = 0;
        time = 0;
        mob.getNavigation().moveTo(door.getX() + 0.5, door.getY(), door.getZ() + 0.5, 1.0);
    }

    @Override
    public boolean canContinueToUse() {
        return door != null && time < 300 && mob.getTarget() != null && pryable(mob.level(), door, mob.level().getBlockState(door));
    }

    @Override
    public void tick() {
        if (door == null) return;
        time++;
        Vec3 c = Vec3.atCenterOf(door);
        mob.getLookControl().setLookAt(c.x, c.y, c.z);
        if (!inReach()) {
            if (time % 20 == 0 || mob.getNavigation().isDone()) mob.getNavigation().moveTo(c.x, door.getY(), c.z, 1.0);
            return;
        }
        mob.getNavigation().stop();
        prying++;
        Level level = mob.level();
        if (prying % 10 == 0) mob.swing(InteractionHand.MAIN_HAND);
        if (prying % 20 == 1) level.playSound(null, door, ModSounds.DOOR_PRY.get(), SoundSource.BLOCKS, 1f, 0.9f + mob.getRandom().nextFloat() * 0.2f);
        if (prying % 4 == 0 && level instanceof ServerLevel world) {
            Vec3 between = mob.getEyePosition().add(c).scale(0.5);
            world.sendParticles(ParticleTypes.CRIT, between.x, between.y, between.z, 3, 0.2, 0.3, 0.2, 0.1);
        }
        if (prying >= PRY_TICKS) {
            open(level, door, level.getBlockState(door));
            door = null;
        }
    }

    /** Forces a door open (it stays open: without power nothing shuts it again). */
    public static void open(Level level, BlockPos p, BlockState s) {
        if (s.getBlock() instanceof SlidingDoorBlock d) d.setOpen(level, s, p, true);
        else if (s.getBlock() instanceof BigDoorBlock d) d.setOpen(level, BigDoorBlock.origin(p, s), true);
        else if (s.getBlock() instanceof LinkableDoor d) d.setDoorOpen(level, d.base(p, s), true);
    }

    private boolean inReach() {
        AABB box = new AABB(door);
        Vec3 p = mob.position();
        double dx = Math.max(Math.max(box.minX - p.x, 0), p.x - box.maxX);
        double dz = Math.max(Math.max(box.minZ - p.z, 0), p.z - box.maxZ);
        double reach = 1.0 + mob.getBbWidth() * 0.5;
        return dx * dx + dz * dz <= reach * reach && Math.abs(p.y - door.getY()) < 2.5;
    }

    @Override
    public void stop() {
        door = null;
        prying = 0;
    }
}
