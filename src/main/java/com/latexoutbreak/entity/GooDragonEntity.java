package com.latexoutbreak.entity;

import com.latexoutbreak.infection.Strain;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.RangedAttackMob;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.ai.goal.ProjectileAttackGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** A winged goo dragon. Glides instead of falling and spits infectious goo from range. */
public class GooDragonEntity extends AbstractLatexBeast implements RangedAttackMob {
    public GooDragonEntity(EntityType<? extends HostileEntity> type, World world) { super(type, world); }

    public static DefaultAttributeContainer.Builder createAttributes() { return beastAttributes(30, 5, 0.26); }

    @Override public Strain strain() { return Strain.DRAGON; }

    @Override
    protected void initAttackGoals() {
        this.goalSelector.add(2, new ProjectileAttackGoal(this, 1.0, 30, 50, 14.0f) {
            @Override
            public boolean canStart() {
                LivingEntity t = GooDragonEntity.this.getTarget();
                return super.canStart() && t != null && GooDragonEntity.this.squaredDistanceTo(t) > 9;
            }
        });
        this.goalSelector.add(3, new MeleeAttackGoal(this, 1.1, false));
    }

    @Override
    public void shootAt(LivingEntity target, float pullProgress) {
        GooSpitEntity spit = new GooSpitEntity(this.getWorld(), this);
        double dx = target.getX() - this.getX();
        double dy = target.getBodyY(0.33) - spit.getY();
        double dz = target.getZ() - this.getZ();
        double flat = Math.sqrt(dx * dx + dz * dz);
        spit.setVelocity(dx, dy + flat * 0.12, dz, 1.3f, 4.0f);
        this.playSound(SoundEvents.ENTITY_LLAMA_SPIT, 1.0f, 0.7f);
        this.getWorld().spawnEntity(spit);
    }

    @Override
    public void tickMovement() {
        super.tickMovement();
        Vec3d v = this.getVelocity();
        if (!this.isOnGround() && !this.isTouchingWater() && v.y < -0.1) {  // glide
            this.setVelocity(v.x, v.y * 0.6, v.z);
            this.fallDistance = 0;
        }
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.ENTITY_HOGLIN_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_HOGLIN_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_HOGLIN_DEATH; }
    @Override public float getSoundPitch() { return 1.3f; }
}
