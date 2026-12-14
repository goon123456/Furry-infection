package com.latexoutbreak.entity;

import com.latexoutbreak.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import com.latexoutbreak.entity.brain.BeastBrain;
import com.latexoutbreak.entity.brain.BeastNavigation;
import com.latexoutbreak.entity.brain.BeastMoveControl;
import com.latexoutbreak.entity.brain.SeaMoveControl;
import com.latexoutbreak.entity.brain.Style;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.monster.Monster;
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

/**
 * Base class for every goo creature. They don't use Minecraft's goal AI: each one thinks with a {@link BeastBrain},
 * which decides what it notices, what it hunts and how. This class is the body: squeezing through vents, ducking
 * under low ceilings, swimming, growing up.
 */
public abstract class AbstractLatexBeast extends Monster implements LatexBeast {
    /** How long a juvenile hatched from a goo crystal takes to grow up: 20 minutes. */
    public static final int GROW_UP_TICKS = 20 * 60 * 20;
    private static final ResourceLocation JUVENILE = LatexOutbreak.id("juvenile");

    /** Ticks until this juvenile is an adult; 0 for adults. */
    private int growTicks;

    /** True while squashed down to crawl through vents. */
    private static final EntityDataAccessor<Boolean> SQUEEZING = SynchedEntityData.defineId(AbstractLatexBeast.class, EntityDataSerializers.BOOLEAN);
    private int squeezeHold;

    /** True while hunched over to fit under a ceiling it's too tall for. */
    private static final EntityDataAccessor<Boolean> DUCKING = SynchedEntityData.defineId(AbstractLatexBeast.class, EntityDataSerializers.BOOLEAN);
    /** True while creeping or lying in wait, low to the ground. */
    private static final EntityDataAccessor<Boolean> STALKING = SynchedEntityData.defineId(AbstractLatexBeast.class, EntityDataSerializers.BOOLEAN);
    /** A ducked creature fits under a two-block ceiling. */
    public static final float DUCK_HEIGHT = 1.9f;
    private static final ResourceLocation DUCK_SLOW = LatexOutbreak.id("ducking");
    private int standRoom;

    private final BeastBrain brain;

    protected AbstractLatexBeast(EntityType<? extends Monster> type, Level world) {
        super(type, world);
        // Vents report this path type; to everything else it's impassable.
        setPathfindingMalus(PathType.UNPASSABLE_RAIL, 0f);
        // Minecraft thinks a cocoa pod can be walked through. It can't, and a jungle tree would hold them up for good.
        setPathfindingMalus(PathType.COCOA, -1f);
        if (aquatic()) {
            this.moveControl = new SeaMoveControl(this);
            setPathfindingMalus(PathType.WATER, 0f);
        } else {
            this.moveControl = new BeastMoveControl(this);
            // A vanilla monster crawls through water at a quarter of walking pace. These swim at about the speed
            // you do without sprinting: water slows them down, it doesn't stop them.
            var swim = getAttribute(Attributes.WATER_MOVEMENT_EFFICIENCY);
            if (swim != null) swim.setBaseValue(0.5);
        }
        this.brain = world.isClientSide ? null : new BeastBrain(this, Style.of(this));
    }

    @Override public BeastBrain brain() { return brain; }

    // ---- moving around ------------------------------------------------------------------------

    /** Sea strains are at home in the water: they swim freely in three dimensions and breathe there. */
    public boolean aquatic() { return false; }

    @Override
    protected PathNavigation createNavigation(Level world) {
        return aquatic() ? new BeastNavigation.Sea(this, world) : new BeastNavigation.Land(this, world);
    }

    /** How tall the pathfinder should take this creature to be: routes may go wherever it could fit by ducking. */
    public float pathHeight() {
        float height = getBbHeight();
        return !isSqueezing() && canDuck() ? Math.min(height, DUCK_HEIGHT) : height;
    }

    @Override
    public void travel(Vec3 input) {
        if (aquatic() && isControlledByLocalInstance() && isInWater()) {
            // free swimming: no sinking, no bobbing
            double y = getY();
            moveRelative(getSpeed(), input);
            move(MoverType.SELF, getDeltaMovement());
            Vec3 v = getDeltaMovement();
            if (horizontalCollision) {
                if (isFree(v.x, v.y + 0.6 - getY() + y, v.z)) v = new Vec3(v.x, 0.3, v.z); // up the bank
                else if (canHopOver()) v = new Vec3(v.x, 0.42, v.z); // over a lily pad or a step in the shallows
            }
            setDeltaMovement(v.scale(0.9));
            calculateEntityAnimation(false);
        } else {
            super.travel(input);
        }
    }

    /** Something low is in the way in the water, with room to get over it. */
    private boolean canHopOver() {
        Vec3 ahead = Vec3.directionFromRotation(0, getYRot()).scale(0.6);
        AABB raised = getBoundingBox().move(0, 1.1, 0);
        return level().noCollision(this, raised) && level().noCollision(this, raised.move(ahead.x, 0, ahead.z));
    }

    @Override public boolean isPushedByFluid() { return !aquatic(); }

    /** The longest drop this creature takes without getting hurt. */
    protected int safeFall() { return 3; }

    /**
     * A vanilla monster with a target walks off any ledge it thinks it will survive, which lands it at the bottom
     * of every pit between it and its prey. These only take a drop that hurts when what they're after is actually
     * down there; otherwise their routes stop at the edge (and they may jump the gap instead).
     */
    @Override
    public int getMaxFallDistance() {
        int safe = safeFall();
        Vec3 goal = brain == null ? null : brain.goal();
        return goal != null && goal.y < getY() - safe ? Math.max(safe, super.getMaxFallDistance()) : safe;
    }

    @Override
    public boolean checkSpawnObstruction(net.minecraft.world.level.LevelReader world) {
        return aquatic() ? world.isUnobstructed(this) : super.checkSpawnObstruction(world);
    }

    // ---- ducking under low ceilings -----------------------------------------------------------

    public boolean isDucking() { return entityData.get(DUCKING); }

    @Override public boolean isStalking() { return entityData.get(STALKING); }

    /** Low to the ground: a stalker creeping up, or anything lying in wait. */
    public void setStalking(boolean stalking) {
        if (isStalking() != stalking) entityData.set(STALKING, stalking);
    }

    private float standingHeight() {
        return super.getDefaultDimensions(getPose()).height() * getScale();
    }

    /** The big ones (tigers, alphas, anything swollen from absorbing rivals) are too tall for a two-block corridor. */
    public boolean canDuck() {
        return standingHeight() > 2.0f;
    }

    private void setDucking(boolean ducking) {
        if (isDucking() == ducking) return;
        entityData.set(DUCKING, ducking);
        AttributeInstance speed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(DUCK_SLOW);
            if (ducking) speed.addTransientModifier(new AttributeModifier(DUCK_SLOW, -0.3, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    /** Would this creature hit its head standing here? Only what's above ducking height counts. */
    private boolean lowCeiling(double x, double y, double z) {
        EntityDimensions standing = super.getDefaultDimensions(getPose()).scale(getScale());
        double half = standing.width() / 2 - 0.02;
        return !level().noCollision(this, new AABB(x - half, y + DUCK_HEIGHT, z - half, x + half, y + standing.height() - 1.0E-4, z + half));
    }

    /** Hunches down just before a low stretch of its route and straightens up once it's through. */
    private void updateDuck() {
        if (!canDuck() || isSqueezing()) {
            setDucking(false);
            return;
        }
        boolean low = lowCeiling(getX(), getY(), getZ());
        Path path = getNavigation().getPath();
        if (!low && path != null && !path.isDone()) {
            for (int i = path.getNextNodeIndex(); i < Math.min(path.getNodeCount(), path.getNextNodeIndex() + 2) && !low; i++) {
                Node node = path.getNode(i);
                if (distanceToSqr(node.x + 0.5, node.y, node.z + 0.5) < 6.25) low = lowCeiling(node.x + 0.5, node.y, node.z + 0.5);
            }
        }
        if (low) {
            standRoom = 0;
            setDucking(true);
        } else if (isDucking() && ++standRoom > 6 && fitsStanding()) {
            setDucking(false);
        }
    }

    // ---- squeezing through vents --------------------------------------------------------------

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SQUEEZING, false);
        builder.define(DUCKING, false);
        builder.define(STALKING, false);
    }

    public boolean isSqueezing() { return entityData.get(SQUEEZING); }

    private void setSqueezing(boolean squeezing) {
        entityData.set(SQUEEZING, squeezing);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        if (SQUEEZING.equals(key) || DUCKING.equals(key)) refreshDimensions();
        super.onSyncedDataUpdated(key);
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        EntityDimensions full = super.getDefaultDimensions(pose);
        float height = full.height() * getScale();
        if (isSqueezing()) return height <= 0.8f ? full : full.scale(1f, 0.8f / height);
        if (isDucking() && height > DUCK_HEIGHT) return full.scale(1f, DUCK_HEIGHT / height);
        return full;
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
        Vec3 goal = brain.goal();
        Path path = getNavigation().getPath();
        boolean blocked = goal != null && distanceToSqr(goal) > 4 && (path == null || !path.canReach() || getNavigation().isDone());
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

    /** No goals: these creatures think with their {@link BeastBrain}, not with Minecraft's goal selector. */
    @Override
    protected void registerGoals() { }

    /** A goo creature takes this long to die: it folds up and pours itself onto the floor (see client BeastAnimator). */
    public static final int DEATH_TICKS = 38;

    @Override
    protected void tickDeath() {
        if (++deathTime >= DEATH_TICKS && !level().isClientSide() && !isRemoved()) {
            level().broadcastEntityEvent(this, (byte) 60);
            remove(RemovalReason.KILLED);
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        updateDuck();
        brain.tick();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && brain != null) brain.onHurt(source);
        return hurt;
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
