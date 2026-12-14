package com.latexoutbreak.entity;

import com.latexoutbreak.infection.Strain;
import java.util.EnumSet;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A big striped goo tiger that pounces on prey from a distance. */
public class GooTigerEntity extends AbstractLatexBeast {
    public GooTigerEntity(EntityType<? extends Monster> type, Level world) { super(type, world); }

    public static AttributeSupplier.Builder createAttributes() {
        return beastAttributes(36, 7, 0.28).add(Attributes.KNOCKBACK_RESISTANCE, 0.4);
    }

    @Override public Strain strain() { return Strain.TIGER; }
    @Override public int infectionPerHit() { return 12; }

    /** A cat lands on its feet: its own pounces off a ledge shouldn't hurt it. */
    @Override
    protected int calculateFallDamage(float fallDistance, float damageMultiplier) {
        return super.calculateFallDamage(fallDistance, damageMultiplier) - 5;
    }

    @Override
    protected void initAttackGoals() {
        this.goalSelector.addGoal(1, new PounceGoal(this));
        super.initAttackGoals();
    }


    /** Leaps at a target 4-10 blocks away. */
    static class PounceGoal extends Goal {
        private final GooTigerEntity tiger;
        private int cooldown;

        PounceGoal(GooTigerEntity tiger) {
            this.tiger = tiger;
            setFlags(EnumSet.of(Flag.JUMP, Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (cooldown > 0) { cooldown--; return false; }
            LivingEntity target = tiger.getTarget();
            if (target == null || !tiger.onGround() || !tiger.hasLineOfSight(target)) return false;
            double d = tiger.distanceToSqr(target);
            return d > 16 && d < 100 && tiger.getRandom().nextInt(8) == 0;
        }

        @Override public boolean canContinueToUse() { return !tiger.onGround(); }

        @Override
        public void start() {
            LivingEntity target = tiger.getTarget();
            if (target == null) return;
            Vec3 dir = new Vec3(target.getX() - tiger.getX(), 0, target.getZ() - tiger.getZ()).normalize();
            double strength = Math.min(1.6, Math.sqrt(tiger.distanceToSqr(target)) * 0.16);
            tiger.setDeltaMovement(dir.x * strength, 0.5, dir.z * strength);
            tiger.getLookControl().setLookAt(target);
            tiger.playSound(com.latexoutbreak.ModSounds.voice(com.latexoutbreak.infection.Strain.TIGER).call(), 1.2f, 1.15f);
            cooldown = 80;
            com.latexoutbreak.anim.BeastActions.play(tiger, com.latexoutbreak.anim.BeastAction.LUNGE);
        }
    }
}
