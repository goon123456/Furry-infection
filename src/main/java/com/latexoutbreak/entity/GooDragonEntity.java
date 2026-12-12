package com.latexoutbreak.entity;

import com.latexoutbreak.infection.Strain;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A winged goo dragon. Glides instead of falling and spits infectious goo from range. */
public class GooDragonEntity extends AbstractLatexBeast implements RangedAttackMob {
    public GooDragonEntity(EntityType<? extends Monster> type, Level world) { super(type, world); }

    public static AttributeSupplier.Builder createAttributes() { return beastAttributes(30, 5, 0.26); }

    @Override public Strain strain() { return Strain.DRAGON; }

    @Override
    protected void initAttackGoals() {
        this.goalSelector.addGoal(2, new RangedAttackGoal(this, 1.0, 30, 50, 14.0f) {
            @Override
            public boolean canUse() {
                LivingEntity t = GooDragonEntity.this.getTarget();
                return super.canUse() && t != null && GooDragonEntity.this.distanceToSqr(t) > 9;
            }
        });
        this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.1, false));
    }

    @Override
    public void performRangedAttack(LivingEntity target, float pullProgress) {
        GooSpitEntity spit = new GooSpitEntity(this.level(), this);
        double dx = target.getX() - this.getX();
        double dy = target.getY(0.33) - spit.getY();
        double dz = target.getZ() - this.getZ();
        double flat = Math.sqrt(dx * dx + dz * dz);
        spit.shoot(dx, dy + flat * 0.12, dz, 1.3f, 4.0f);
        this.playSound(com.latexoutbreak.ModSounds.SPIT.get(), 1.0f, 0.9f + this.getRandom().nextFloat() * 0.2f);
        this.level().addFreshEntity(spit);
        com.latexoutbreak.anim.BeastActions.play(this, com.latexoutbreak.anim.BeastAction.SPIT);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        Vec3 v = this.getDeltaMovement();
        if (!this.onGround() && !this.isInWater() && v.y < -0.1) {  // glide
            this.setDeltaMovement(v.x, v.y * 0.6, v.z);
            this.fallDistance = 0;
        }
    }

}
