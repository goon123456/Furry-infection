package com.latexoutbreak.entity;

import com.latexoutbreak.ModSounds;
import net.minecraft.block.BlockState;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.BlockPos;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.world.World;

/** Base class for the land beasts: melee hunters that wander, chase and infect. */
public abstract class AbstractLatexBeast extends HostileEntity implements LatexBeast {
    protected AbstractLatexBeast(EntityType<? extends HostileEntity> type, World world) {
        super(type, world);
    }

    public static DefaultAttributeContainer.Builder beastAttributes(double health, double damage, double speed) {
        return HostileEntity.createHostileAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, health)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, damage)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, speed)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 35.0)
                .add(EntityAttributes.GENERIC_ARMOR, 2.0);
    }

    @Override
    protected void initGoals() {
        this.goalSelector.add(0, new SwimGoal(this));
        initAttackGoals();
        this.goalSelector.add(7, new WanderAroundFarGoal(this, 0.9));
        this.goalSelector.add(8, new LookAtEntityGoal(this, PlayerEntity.class, 8.0f));
        this.goalSelector.add(8, new LookAroundGoal(this));
        initTargets();
    }

    protected void initAttackGoals() {
        this.goalSelector.add(2, new MeleeAttackGoal(this, 1.15, false));
    }

    protected void initTargets() {
        LatexBeast.setUpTargets(this, this.targetSelector);
    }

    /** Extra effect after a successful hit (poison, invisibility...). */
    protected void afterHit(Entity target) { }

    @Override
    public boolean tryAttack(Entity target) {
        boolean hit = super.tryAttack(target);
        if (hit) {
            LatexBeast.onHit(this, this, target);
            afterHit(target);
        }
        return hit;
    }

    @Override
    public void tickMovement() {
        super.tickMovement();
        LatexBeast.maybeDripGoo(this, this);
    }

    @Override protected SoundEvent getAmbientSound() { return ModSounds.voice(strain()).ambient(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return ModSounds.voice(strain()).hurt(); }
    @Override protected SoundEvent getDeathSound() { return ModSounds.voice(strain()).death(); }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(ModSounds.GOO_STEP, 0.35f, 0.9f + this.random.nextFloat() * 0.2f);
    }
}
