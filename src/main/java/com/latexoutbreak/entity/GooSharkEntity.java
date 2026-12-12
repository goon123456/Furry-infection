package com.latexoutbreak.entity;

import com.latexoutbreak.ModSounds;
import net.minecraft.block.BlockState;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.BlockPos;

import com.latexoutbreak.infection.Strain;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.DrownedEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Difficulty;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.World;

/** A latex shark-person that hunts in oceans and rivers. */
public class GooSharkEntity extends DrownedEntity implements LatexBeast {
    public GooSharkEntity(EntityType<? extends DrownedEntity> type, World world) {
        super(type, world);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return ZombieEntity.createZombieAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 24.0)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 5.0)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.26)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 40.0)
                .add(EntityAttributes.ZOMBIE_SPAWN_REINFORCEMENTS, 0.0);
    }

    public static boolean canSharkSpawn(EntityType<GooSharkEntity> type, ServerWorldAccess world, SpawnReason reason, BlockPos pos, Random random) {
        if (world.getDifficulty() == Difficulty.PEACEFUL) return false;
        if (!world.getFluidState(pos).isIn(FluidTags.WATER)) return false;
        return reason == SpawnReason.SPAWNER || HostileEntity.isSpawnDark(world, pos, random);
    }

    @Override public Strain strain() { return Strain.SHARK; }
    @Override public int infectionPerHit() { return 12; }

    @Override
    protected void initCustomGoals() {
        super.initCustomGoals(); // keeps the drowned swimming AI
        LatexBeast.setUpTargets(this, this.targetSelector);
    }

    @Override
    public boolean tryAttack(Entity target) {
        boolean hit = super.tryAttack(target);
        if (hit) LatexBeast.onHit(this, this, target);
        return hit;
    }

    @Override protected boolean burnsInDaylight() { return false; }
    @Override protected void initEquipment(Random random, LocalDifficulty difficulty) { }
    @Override protected void applyAttributeModifiers(float chanceMultiplier) { }

    @Override protected SoundEvent getAmbientSound() { return ModSounds.voice(strain()).ambient(); }
    @Override protected SoundEvent getSwimSound() { return ModSounds.GOO_STEP; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return ModSounds.voice(strain()).hurt(); }
    @Override protected SoundEvent getDeathSound() { return ModSounds.voice(strain()).death(); }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(ModSounds.GOO_STEP, 0.35f, 0.9f + this.random.nextFloat() * 0.2f);
    }
}
