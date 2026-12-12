package com.latexoutbreak.entity.ai;

import com.latexoutbreak.ModSounds;
import com.latexoutbreak.entity.LatexBeast;
import java.util.EnumSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Stalker hunting: while its prey watches, the beast only creeps forward slowly. The moment the player looks away
 * it rushes in, and from close enough it lunges. Up close the normal melee goal takes over.
 */
public class StalkGoal<T extends PathfinderMob & LatexBeast> extends Goal {
    private static final double CREEP_SPEED = 0.15, RUSH_SPEED = 1.4;
    private final T mob;
    private int lungeCooldown, repath;
    private boolean watched;

    public StalkGoal(T mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP, Flag.LOOK));
    }

    /** Is the player looking roughly towards this mob, with nothing in the way? */
    public static boolean isWatchedBy(LivingEntity mob, Player player) {
        Vec3 look = player.getViewVector(1f).normalize();
        Vec3 to = mob.getEyePosition().subtract(player.getEyePosition());
        double d = to.length();
        if (d < 1e-3) return true;
        return look.dot(to.scale(1 / d)) > 0.55 && player.hasLineOfSight(mob);
    }

    private Player prey() {
        return mob.getTarget() instanceof Player p && p.isAlive() && !p.isSpectator() && !p.isCreative() ? p : null;
    }

    @Override
    public boolean canUse() {
        Player p = prey();
        if (p == null) return false;
        double d = mob.distanceToSqr(p);
        return d > 2.5 * 2.5 && d < 32 * 32;
    }

    @Override public boolean canContinueToUse() { return canUse(); }

    @Override public boolean requiresUpdateEveryTick() { return true; }

    @Override
    public void start() {
        if (mob instanceof LatexBeast.Stalker s) s.setStalking(true);
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
        watched = false;
        if (mob instanceof LatexBeast.Stalker s) s.setStalking(false);
    }

    /** For the renderer and sounds: is the stalker currently frozen under someone's gaze? */
    public boolean isWatched() { return watched; }

    @Override
    public void tick() {
        Player p = prey();
        if (p == null) return;
        if (lungeCooldown > 0) lungeCooldown--;
        mob.getLookControl().setLookAt(p, 30f, 30f);
        boolean nowWatched = isWatchedBy(mob, p);
        if (nowWatched != watched) repath = 0;
        watched = nowWatched;

        double d = Math.sqrt(mob.distanceToSqr(p));
        if (!watched && lungeCooldown == 0 && mob.onGround() && d < 9 && d > 3 && mob.hasLineOfSight(p)) {
            Vec3 dir = new Vec3(p.getX() - mob.getX(), 0, p.getZ() - mob.getZ()).normalize();
            double strength = Math.min(1.3, d * 0.17);
            mob.setDeltaMovement(dir.x * strength, 0.42, dir.z * strength);
            mob.playSound(ModSounds.voice(mob.strain()).call(), 0.9f, 1.25f);
            lungeCooldown = 50;
            com.latexoutbreak.anim.BeastActions.play(mob, com.latexoutbreak.anim.BeastAction.LUNGE);
            return;
        }
        if (--repath <= 0) {
            repath = 5;
            mob.getNavigation().moveTo(p, watched ? CREEP_SPEED : RUSH_SPEED);
        }
    }
}
