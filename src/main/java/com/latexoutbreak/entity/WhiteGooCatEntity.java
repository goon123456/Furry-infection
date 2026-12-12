package com.latexoutbreak.entity;

import com.latexoutbreak.infection.Strain;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.ai.goal.ZombieAttackGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.World;

/** A fast, agile cat made of white latex. Fragile but quick. */
public class WhiteGooCatEntity extends ZombieEntity implements LatexBeast {
    public WhiteGooCatEntity(EntityType<? extends ZombieEntity> type, World world) {
        super(type, world);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return ZombieEntity.createZombieAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 16.0)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 3.0)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.34)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 40.0)
                .add(EntityAttributes.ZOMBIE_SPAWN_REINFORCEMENTS, 0.0);
    }

    @Override public Strain strain() { return Strain.WHITE; }

    @Override
    protected void initCustomGoals() {
        this.goalSelector.add(2, new ZombieAttackGoal(this, 1.1, false));
        this.goalSelector.add(7, new WanderAroundFarGoal(this, 1.0));
        LatexBeast.setUpTargets(this, this.targetSelector);
    }

    @Override
    public boolean tryAttack(Entity target) {
        boolean hit = super.tryAttack(target);
        if (hit) LatexBeast.onHit(this, this, target);
        return hit;
    }

    @Override
    public void tickMovement() {
        super.tickMovement();
        LatexBeast.maybeDripGoo(this, this);
    }

    // No zombie stuff: no burning, no drowning conversion, no tools, no reinforcements.
    @Override protected boolean burnsInDaylight() { return false; }
    @Override protected boolean canConvertInWater() { return false; }
    @Override protected void initEquipment(Random random, LocalDifficulty difficulty) { }
    @Override protected void applyAttributeModifiers(float chanceMultiplier) { }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.ENTITY_CAT_HISS; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_CAT_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_CAT_DEATH; }
    @Override protected SoundEvent getStepSound() { return SoundEvents.BLOCK_HONEY_BLOCK_STEP; }
}
