package com.latexoutbreak.entity;

import com.latexoutbreak.infection.Strain;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.EnumSet;

/** A big striped goo tiger that pounces on prey from a distance. */
public class GooTigerEntity extends AbstractLatexBeast {
    public GooTigerEntity(EntityType<? extends HostileEntity> type, World world) { super(type, world); }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return beastAttributes(36, 7, 0.28).add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.4);
    }

    @Override public Strain strain() { return Strain.TIGER; }
    @Override public int infectionPerHit() { return 12; }

    @Override
    protected void initAttackGoals() {
        this.goalSelector.add(1, new PounceGoal(this));
        super.initAttackGoals();
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.ENTITY_OCELOT_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_OCELOT_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_OCELOT_DEATH; }
    @Override public float getSoundPitch() { return 0.6f; }

    /** Leaps at a target 4-10 blocks away. */
    static class PounceGoal extends Goal {
        private final GooTigerEntity tiger;
        private int cooldown;

        PounceGoal(GooTigerEntity tiger) {
            this.tiger = tiger;
            setControls(EnumSet.of(Control.JUMP, Control.MOVE));
        }

        @Override
        public boolean canStart() {
            if (cooldown > 0) { cooldown--; return false; }
            LivingEntity target = tiger.getTarget();
            if (target == null || !tiger.isOnGround() || !tiger.canSee(target)) return false;
            double d = tiger.squaredDistanceTo(target);
            return d > 16 && d < 100 && tiger.getRandom().nextInt(8) == 0;
        }

        @Override public boolean shouldContinue() { return !tiger.isOnGround(); }

        @Override
        public void start() {
            LivingEntity target = tiger.getTarget();
            if (target == null) return;
            Vec3d dir = new Vec3d(target.getX() - tiger.getX(), 0, target.getZ() - tiger.getZ()).normalize();
            double strength = Math.min(1.6, Math.sqrt(tiger.squaredDistanceTo(target)) * 0.16);
            tiger.setVelocity(dir.x * strength, 0.5, dir.z * strength);
            tiger.getLookControl().lookAt(target);
            tiger.playSound(SoundEvents.ENTITY_RAVAGER_ROAR, 0.6f, 1.6f);
            cooldown = 80;
        }
    }
}
