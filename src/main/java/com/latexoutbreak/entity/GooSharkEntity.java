package com.latexoutbreak.entity;

import com.latexoutbreak.ModSounds;
import com.latexoutbreak.infection.Strain;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;

/** A latex shark-person that hunts in oceans and rivers. */
public class GooSharkEntity extends Drowned implements LatexBeast {
    public GooSharkEntity(EntityType<? extends Drowned> type, Level world) {
        super(type, world);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Zombie.createAttributes()
                .add(Attributes.MAX_HEALTH, 24.0)
                .add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(Attributes.MOVEMENT_SPEED, 0.26)
                .add(Attributes.FOLLOW_RANGE, 40.0)
                .add(Attributes.SPAWN_REINFORCEMENTS_CHANCE, 0.0);
    }

    public static boolean canSharkSpawn(EntityType<GooSharkEntity> type, ServerLevelAccessor world, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (world.getDifficulty() == Difficulty.PEACEFUL) return false;
        if (!world.getFluidState(pos).is(FluidTags.WATER)) return false;
        return reason == MobSpawnType.SPAWNER || Monster.isDarkEnoughToSpawn(world, pos, random);
    }

    @Override public Strain strain() { return Strain.SHARK; }
    @Override public int infectionPerHit() { return 12; }

    @Override
    protected void addBehaviourGoals() {
        super.addBehaviourGoals(); // keeps the drowned swimming AI
        this.goalSelector.addGoal(0, new com.latexoutbreak.entity.ai.SurfaceChaseGoal(this, () -> this.groundNavigation));
        this.goalSelector.removeAllGoals(goal -> goal instanceof net.minecraft.world.entity.ai.goal.RemoveBlockGoal); // no trampling turtle eggs
        LatexBeast.setUpTargets(this, this.targetSelector);
    }

    /**
     * The drowned this is built on come with zombie habits that don't suit it: babies, chicken jockeys, a pumpkin
     * on the head at Halloween, hoarding dropped gear, and turning the villagers it kills into zombies.
     */
    @Override
    public net.minecraft.world.entity.SpawnGroupData finalizeSpawn(ServerLevelAccessor world, DifficultyInstance difficulty, MobSpawnType reason,
                                                                   @javax.annotation.Nullable net.minecraft.world.entity.SpawnGroupData data) {
        if (data == null) data = new Zombie.ZombieGroupData(false, false);
        data = super.finalizeSpawn(world, difficulty, reason, data);
        setBaby(false);
        setCanPickUpLoot(false);
        setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.item.ItemStack.EMPTY);
        return data;
    }

    @Override
    public boolean killedEntity(net.minecraft.server.level.ServerLevel world, net.minecraft.world.entity.LivingEntity victim) {
        return true; // no zombie villagers
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) LatexBeast.onHit(this, this, target);
        return hit;
    }

    @Override protected boolean isSunSensitive() { return false; }
    @Override protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) { }
    @Override protected void handleAttributes(float chanceMultiplier) { }

    @Override protected SoundEvent getAmbientSound() { return ModSounds.voice(strain()).ambient(); }
    @Override protected SoundEvent getSwimSound() { return ModSounds.GOO_STEP.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return ModSounds.voice(strain()).hurt(); }
    @Override protected SoundEvent getDeathSound() { return ModSounds.voice(strain()).death(); }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(ModSounds.GOO_STEP.get(), 0.35f, 0.9f + this.random.nextFloat() * 0.2f);
    }
}
