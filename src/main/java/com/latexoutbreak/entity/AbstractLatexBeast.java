package com.latexoutbreak.entity;

import com.latexoutbreak.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import com.latexoutbreak.LatexOutbreak;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;

/** Base class for the land beasts: melee hunters that wander, chase and infect. */
public abstract class AbstractLatexBeast extends Monster implements LatexBeast {
    /** How long a juvenile hatched from a goo crystal takes to grow up: 20 minutes. */
    public static final int GROW_UP_TICKS = 20 * 60 * 20;
    private static final ResourceLocation JUVENILE = LatexOutbreak.id("juvenile");

    /** Ticks until this juvenile is an adult; 0 for adults. */
    private int growTicks;

    /** True while squashed down to crawl through vents. */
    private static final EntityDataAccessor<Boolean> SQUEEZING = SynchedEntityData.defineId(AbstractLatexBeast.class, EntityDataSerializers.BOOLEAN);
    private int squeezeHold;

    protected AbstractLatexBeast(EntityType<? extends Monster> type, Level world) {
        super(type, world);
        // Vents report this path type; to everything else it's impassable.
        setPathfindingMalus(PathType.UNPASSABLE_RAIL, 0f);
    }

    // ---- squeezing through vents --------------------------------------------------------------

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SQUEEZING, false);
    }

    public boolean isSqueezing() { return entityData.get(SQUEEZING); }

    private void setSqueezing(boolean squeezing) {
        entityData.set(SQUEEZING, squeezing);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        if (SQUEEZING.equals(key)) refreshDimensions();
        super.onSyncedDataUpdated(key);
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        EntityDimensions full = super.getDefaultDimensions(pose);
        if (!isSqueezing()) return full;
        float height = full.height() * getScale();
        return height <= 0.8f ? full : full.scale(1f, 0.8f / height);
    }

    /** A vent block at foot or head level within {@code reach} blocks (0 = touching this creature). */
    private boolean ventNearby(double reach) {
        AABB box = getBoundingBox().inflate(reach + 0.05, 0, reach + 0.05);
        BlockPos min = BlockPos.containing(box.minX, box.minY + 0.05, box.minZ);
        BlockPos max = BlockPos.containing(box.maxX, box.minY + 1.0, box.maxZ);
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            if (level().getBlockState(pos).getBlock() instanceof com.latexoutbreak.facility.VentBlock) return true;
        }
        return false;
    }

    private boolean fitsStanding() {
        AABB standing = super.getDefaultDimensions(getPose()).scale(getScale()).makeBoundingBox(position()).deflate(1.0E-4);
        return level().noCollision(this, standing);
    }

    /**
     * Creatures squeeze down when they're in a vent, or when their prey is out of reach and there's a vent close by;
     * a squeezed creature's paths can then go through vent tunnels. They stand back up once they're out.
     */
    private void updateSqueeze() {
        if (isSqueezing()) {
            if (squeezeHold > 0) squeezeHold -= 10;
            else if (!ventNearby(0.6) && fitsStanding()) setSqueezing(false);
            return;
        }
        LivingEntity target = getTarget();
        Path path = getNavigation().getPath();
        boolean blocked = target != null && distanceToSqr(target) > 4 && (path == null || !path.canReach() || getNavigation().isDone());
        if (ventNearby(0) || (blocked && ventNearby(3))) {
            setSqueezing(true);
            squeezeHold = 40;
            getNavigation().recomputePath();
        }
    }

    // ---- juveniles ----------------------------------------------------------------------------

    public boolean isJuvenile() { return growTicks > 0; }

    /** Makes this a small, weak juvenile that grows into an adult over the given number of ticks. */
    public void setJuvenile(int ticks) {
        growTicks = Math.max(0, ticks);
        applyJuvenileModifiers();
        setHealth(getMaxHealth());
    }

    private void applyJuvenileModifiers() {
        boolean young = isJuvenile();
        juvenileModifier(Attributes.SCALE, young ? -0.45 : 0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        juvenileModifier(Attributes.MAX_HEALTH, young ? -0.5 : 0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        juvenileModifier(Attributes.ATTACK_DAMAGE, young ? -0.5 : 0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        if (getHealth() > getMaxHealth()) setHealth(getMaxHealth());
    }

    private void juvenileModifier(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute,
                                  double amount, AttributeModifier.Operation op) {
        AttributeInstance instance = getAttribute(attribute);
        if (instance == null) return;
        instance.removeModifier(JUVENILE);
        if (amount != 0) instance.addPermanentModifier(new AttributeModifier(JUVENILE, amount, op));
    }

    /** Juveniles grow up all at once, in a burst of goo. */
    public void growUp() {
        if (!isJuvenile()) return;
        growTicks = 0;
        applyJuvenileModifiers();
        setHealth(getMaxHealth());
        if (level() instanceof ServerLevel world) {
            world.sendParticles(com.latexoutbreak.infection.Infection.particleFor(strain()), getX(), getY(0.5), getZ(),
                    30, 0.4, 0.6, 0.4, 0.05);
            world.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY(0.5), getZ(), 6, 0.4, 0.6, 0.4, 0.0);
            playSound(ModSounds.TRANSFORM.get(), 0.8f, 1.3f);
            com.latexoutbreak.anim.BeastActions.play(this, com.latexoutbreak.anim.BeastAction.GROW);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (growTicks > 0) tag.putInt("GrowTicks", growTicks);
        if (isSqueezing()) tag.putBoolean("Squeezing", true);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        growTicks = tag.getInt("GrowTicks");
        setSqueezing(tag.getBoolean("Squeezing"));
    }

    @Override
    protected int getBaseExperienceReward() {
        return isJuvenile() ? 1 : super.getBaseExperienceReward();
    }

    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * (isJuvenile() ? 1.4f : 1f);
    }

    public static AttributeSupplier.Builder beastAttributes(double health, double damage, double speed) {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, health)
                .add(Attributes.ATTACK_DAMAGE, damage)
                .add(Attributes.MOVEMENT_SPEED, speed)
                .add(Attributes.FOLLOW_RANGE, 35.0)
                .add(Attributes.ARMOR, 2.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        initAttackGoals();
        this.goalSelector.addGoal(1, new com.latexoutbreak.entity.ai.PryDoorGoal(this));
        this.goalSelector.addGoal(5, new com.latexoutbreak.entity.ai.SabotageGoal(this));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.9));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0f));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        initTargets();
    }

    protected void initAttackGoals() {
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, false));
    }

    protected void initTargets() {
        LatexBeast.setUpTargets(this, this.targetSelector);
    }

    /** Extra effect after a successful hit (poison, invisibility...). */
    protected void afterHit(Entity target) { }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) {
            LatexBeast.onHit(this, this, target);
            afterHit(target);
        }
        return hit;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        LatexBeast.maybeDripGoo(this, this);
        if (!level().isClientSide && tickCount % 10 == 0) updateSqueeze();
        // Bolder in the dark: a blackout makes them quicker.
        if (!level().isClientSide && tickCount % 40 == 0 && level().getMaxLocalRawBrightness(blockPosition()) <= 4) {
            addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED, 60, 0, true, false));
        }
        if (!level().isClientSide && growTicks > 0 && --growTicks == 0) {
            growTicks = 1;
            growUp();
        }
    }

    @Override protected SoundEvent getAmbientSound() { return ModSounds.voice(strain()).ambient(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return ModSounds.voice(strain()).hurt(); }
    @Override protected SoundEvent getDeathSound() { return ModSounds.voice(strain()).death(); }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(ModSounds.GOO_STEP.get(), 0.35f, 0.9f + this.random.nextFloat() * 0.2f);
    }
}
