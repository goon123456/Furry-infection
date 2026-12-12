package com.latexoutbreak.entity;

import com.latexoutbreak.infection.Strain;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.FleeEntityGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.world.World;

/** A skittish antlered goo deer. Runs from you, but charges if you get too close. */
public class GooDeerEntity extends AbstractLatexBeast {
    public GooDeerEntity(EntityType<? extends HostileEntity> type, World world) { super(type, world); }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return beastAttributes(24, 5, 0.3).add(EntityAttributes.GENERIC_ATTACK_KNOCKBACK, 1.5);
    }

    @Override public Strain strain() { return Strain.DEER; }

    @Override
    protected void initAttackGoals() {
        this.goalSelector.add(2, new MeleeAttackGoal(this, 1.35, false));
        this.goalSelector.add(3, new FleeEntityGoal<>(this, PlayerEntity.class, 12.0f, 1.0, 1.4,
                p -> this.getTarget() == null && LatexBeast.isEnemy(this, p)));
    }

    @Override
    protected void initTargets() {
        this.targetSelector.add(1, new RevengeGoal(this));
        this.targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, 5, true, false,
                p -> LatexBeast.isEnemy(this, p) && this.squaredDistanceTo(p) < 16));
    }

    @Override
    protected void mobTick() {
        super.mobTick();
        LivingEntity target = getTarget();
        // Lose interest once you back off, unless you hurt it.
        if (target != null && target != getAttacker() && squaredDistanceTo(target) > 100) setTarget(null);
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.ENTITY_GOAT_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_GOAT_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_GOAT_DEATH; }
}
