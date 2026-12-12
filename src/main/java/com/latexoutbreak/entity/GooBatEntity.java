package com.latexoutbreak.entity;

import com.latexoutbreak.infection.Strain;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.control.FlightMoveControl;
import net.minecraft.entity.ai.goal.FlyGoal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.pathing.BirdNavigation;
import net.minecraft.entity.ai.pathing.EntityNavigation;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.World;

/** A small flying goo bat that lives in caves and swoops down to bite. */
public class GooBatEntity extends AbstractLatexBeast {
    public GooBatEntity(EntityType<? extends HostileEntity> type, World world) {
        super(type, world);
        this.moveControl = new FlightMoveControl(this, 20, true);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return beastAttributes(10, 2.5, 0.3).add(EntityAttributes.GENERIC_FLYING_SPEED, 0.7);
    }

    public static boolean canBatSpawn(EntityType<GooBatEntity> type, ServerWorldAccess world, SpawnReason reason, BlockPos pos, Random random) {
        if (reason == SpawnReason.SPAWNER) return true;
        return pos.getY() < 50 && !world.isSkyVisible(pos) && HostileEntity.canSpawnInDark(type, world, reason, pos, random);
    }

    @Override public Strain strain() { return Strain.BAT; }
    @Override public int infectionPerHit() { return 6; }

    @Override
    protected EntityNavigation createNavigation(World world) {
        BirdNavigation nav = new BirdNavigation(this, world);
        nav.setCanPathThroughDoors(false);
        nav.setCanSwim(true);
        nav.setCanEnterOpenDoors(true);
        return nav;
    }

    @Override
    protected void initGoals() {
        this.goalSelector.add(0, new SwimGoal(this));
        this.goalSelector.add(2, new MeleeAttackGoal(this, 1.4, true));
        this.goalSelector.add(6, new FlyGoal(this, 1.0));
        this.goalSelector.add(8, new LookAroundGoal(this));
        initTargets();
    }

    @Override
    public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource damageSource) { return false; }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.ENTITY_BAT_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_BAT_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_BAT_DEATH; }
    @Override public float getSoundPitch() { return 0.8f; }
}
