package com.latexoutbreak.entity.ai;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.entity.AbstractLatexBeast;
import com.latexoutbreak.power.BreakerBlock;
import com.latexoutbreak.power.BreakerBlockEntity;
import com.latexoutbreak.power.GeneratorBlock;
import com.latexoutbreak.power.GeneratorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/**
 * Now and then an idle goo creature goes for the facility's power: it walks up to a running generator or a live
 * breaker box and claws at it until the generator breaks down or the breaker trips (gamerule doGooSabotage).
 */
public class SabotageGoal extends Goal {
    private static final int SEARCH = 16;
    private final AbstractLatexBeast mob;
    private @Nullable BlockPos target;
    private int cooldown;
    private int clawing;
    private int time;

    public SabotageGoal(AbstractLatexBeast mob) {
        this.mob = mob;
        this.cooldown = 600 + mob.getRandom().nextInt(1200);
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (--cooldown > 0 || mob.getTarget() != null || mob.isJuvenile()) return false;
        cooldown = 400 + mob.getRandom().nextInt(1200);
        if (!(mob.level() instanceof ServerLevel level) || !level.getGameRules().getBoolean(LatexOutbreak.DO_GOO_SABOTAGE)) return false;
        target = find(level);
        return target != null;
    }

    private @Nullable BlockPos find(ServerLevel level) {
        BlockPos at = mob.blockPosition();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (int cx = SectionPos.blockToSectionCoord(at.getX() - SEARCH); cx <= SectionPos.blockToSectionCoord(at.getX() + SEARCH); cx++) {
            for (int cz = SectionPos.blockToSectionCoord(at.getZ() - SEARCH); cz <= SectionPos.blockToSectionCoord(at.getZ() + SEARCH); cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                for (BlockEntity be : level.getChunk(cx, cz).getBlockEntities().values()) {
                    if (!worthWrecking(be)) continue;
                    double d = be.getBlockPos().distSqr(at);
                    if (d < SEARCH * SEARCH && d < bestDist) {
                        bestDist = d;
                        best = be.getBlockPos();
                    }
                }
            }
        }
        return best;
    }

    private static boolean worthWrecking(BlockEntity be) {
        if (be instanceof GeneratorBlockEntity gen) return !gen.isBroken() && gen.isOn();
        if (be instanceof BreakerBlockEntity) return be.getBlockState().getValue(BreakerBlock.ON);
        return false;
    }

    @Override
    public void start() {
        clawing = 0;
        time = 0;
        moveTo();
    }

    /** Walks to the open space beside the machine that's closest (pathing to the solid block itself stops short). */
    private void moveTo() {
        if (target == null) return;
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            BlockPos p = target.relative(dir);
            if (!mob.level().getBlockState(p).getCollisionShape(mob.level(), p).isEmpty()) continue;
            if (!mob.level().getBlockState(p.above()).getCollisionShape(mob.level(), p.above()).isEmpty()) continue;
            double d = p.distSqr(mob.blockPosition());
            if (d < bestDist) {
                bestDist = d;
                best = p;
            }
        }
        BlockPos goal = best != null ? best : target;
        var path = mob.getNavigation().createPath(goal, 0);
        if (path != null) mob.getNavigation().moveTo(path, 1.0);
    }

    @Override
    public boolean canContinueToUse() {
        return target != null && mob.getTarget() == null && time < 400 && worthWrecking(mob.level().getBlockEntity(target));
    }

    @Override
    public void tick() {
        if (target == null) return;
        time++;
        Vec3 c = Vec3.atCenterOf(target);
        mob.getLookControl().setLookAt(c.x, c.y, c.z);
        // in reach once its body is within a block or so of the machine, whatever size the creature is
        if (!inReach()) {
            if (time % 20 == 0 || mob.getNavigation().isDone()) moveTo();
            return;
        }
        mob.getNavigation().stop();
        clawing++;
        if (clawing % 10 == 0) {
            mob.swing(InteractionHand.MAIN_HAND);
            mob.level().playSound(null, target, SoundEvents.ZOMBIE_ATTACK_IRON_DOOR, SoundSource.HOSTILE, 0.6f, 1.3f);
        }
        if (clawing >= 50 && mob.level() instanceof ServerLevel level) {
            BlockState s = level.getBlockState(target);
            if (s.getBlock() instanceof GeneratorBlock) GeneratorBlock.wreck(level, target);
            else if (s.getBlock() instanceof BreakerBlock) BreakerBlock.trip(level, target);
            target = null;
        }
    }

    /** Close enough to claw at it: within reach of the machine's nearest face (big creatures can't stand flush). */
    private boolean inReach() {
        AABB box = new AABB(target);
        Vec3 p = mob.position();
        double dx = Math.max(Math.max(box.minX - p.x, 0), p.x - box.maxX);
        double dz = Math.max(Math.max(box.minZ - p.z, 0), p.z - box.maxZ);
        double reach = 1.0 + mob.getBbWidth() * 0.5;
        return dx * dx + dz * dz <= reach * reach && Math.abs(p.y - target.getY()) < 2;
    }

    @Override
    public void stop() {
        target = null;
        clawing = 0;
    }
}
