package com.latexoutbreak.entity;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.ModSounds;
import com.latexoutbreak.infection.Strain;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import org.jetbrains.annotations.Nullable;

/**
 * A pack-hunting wolf made of dark latex. Packs spawn together around a bigger alpha: the alpha shares its prey
 * with the pack, its howl rallies them, and packmates near it hit harder and run faster.
 */
public class DarkGooWolfEntity extends AbstractLatexBeast {
    private static final EntityDataAccessor<Boolean> ALPHA = SynchedEntityData.defineId(DarkGooWolfEntity.class, EntityDataSerializers.BOOLEAN);
    private static final ResourceLocation ALPHA_BONUS = LatexOutbreak.id("alpha");
    private static final double PACK_RANGE = 20;
    private LivingEntity lastHowledAt;

    public DarkGooWolfEntity(EntityType<? extends Monster> type, Level world) { super(type, world); }

    public static AttributeSupplier.Builder createAttributes() { return beastAttributes(28, 4, 0.27); }

    @Override public Strain strain() { return Strain.DARK; }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ALPHA, false);
    }

    public boolean isAlpha() { return entityData.get(ALPHA); }

    public void setAlpha(boolean alpha) {
        entityData.set(ALPHA, alpha);
        bonus(Attributes.MAX_HEALTH, alpha ? 16 : 0, AttributeModifier.Operation.ADD_VALUE);
        bonus(Attributes.ATTACK_DAMAGE, alpha ? 2 : 0, AttributeModifier.Operation.ADD_VALUE);
        bonus(Attributes.SCALE, alpha ? 0.3 : 0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        bonus(Attributes.KNOCKBACK_RESISTANCE, alpha ? 0.4 : 0, AttributeModifier.Operation.ADD_VALUE);
        setHealth(getMaxHealth());
    }

    private void bonus(Holder<Attribute> attribute, double amount, AttributeModifier.Operation op) {
        AttributeInstance instance = getAttribute(attribute);
        if (instance == null) return;
        instance.removeModifier(ALPHA_BONUS);
        if (amount != 0) instance.addPermanentModifier(new AttributeModifier(ALPHA_BONUS, amount, op));
    }

    /** Shared by a group spawning together, so the first wolf of each pack becomes its alpha. */
    private static class PackData implements SpawnGroupData { }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor world, DifficultyInstance difficulty, MobSpawnType reason, @Nullable SpawnGroupData data) {
        data = super.finalizeSpawn(world, difficulty, reason, data);
        boolean natural = reason == MobSpawnType.NATURAL || reason == MobSpawnType.CHUNK_GENERATION;
        if (natural && !(data instanceof PackData)) {
            if (fitsAsAlpha(world)) setAlpha(true);
            return new PackData();
        }
        if (reason == MobSpawnType.SPAWN_EGG && random.nextInt(4) == 0 && fitsAsAlpha(world)) setAlpha(true);
        return data;
    }

    /**
     * The spot was only checked for an ordinary wolf. An alpha is 30% bigger, and under a low cave roof it would
     * grow into the rock and suffocate, so there the pack goes without one.
     */
    private boolean fitsAsAlpha(ServerLevelAccessor world) {
        return world.noCollision(this, getType().getDimensions().scale(1.3f).makeBoundingBox(position()).deflate(1.0E-4));
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(6, new FollowAlphaGoal(this));
    }

    private List<DarkGooWolfEntity> pack() {
        return level().getEntitiesOfClass(DarkGooWolfEntity.class, getBoundingBox().inflate(PACK_RANGE),
                w -> w != this && w.isAlive() && !w.isAlpha());
    }

    private DarkGooWolfEntity nearestAlpha() {
        DarkGooWolfEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (DarkGooWolfEntity w : level().getEntitiesOfClass(DarkGooWolfEntity.class, getBoundingBox().inflate(PACK_RANGE),
                w -> w != this && w.isAlive() && w.isAlpha())) {
            double d = distanceToSqr(w);
            if (d < bestD) { bestD = d; best = w; }
        }
        return best;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!isAlpha()) return;
        LivingEntity target = getTarget();
        // A howl when the alpha picks its prey, and the whole pack turns on it.
        if (target != null && target != lastHowledAt && target.isAlive()) {
            lastHowledAt = target;
            playSound(ModSounds.voice(strain()).call(), 2.0f, 0.8f);
            com.latexoutbreak.anim.BeastActions.play(this, com.latexoutbreak.anim.BeastAction.HOWL);
            for (DarkGooWolfEntity w : pack()) if (w.getTarget() == null) w.setTarget(target);
        } else if (target == null) {
            lastHowledAt = null;
        }
        if (tickCount % 40 == 0) {
            for (DarkGooWolfEntity w : pack()) {
                w.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 80, 0, true, true));
                w.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 80, 0, true, true));
                if (target != null && w.getTarget() == null) w.setTarget(target);
            }
            if (level() instanceof ServerLevel world && target != null) {
                world.sendParticles(ParticleTypes.SQUID_INK, getX(), getEyeY() + 0.3, getZ(), 3, 0.2, 0.1, 0.2, 0.01);
            }
        }
    }

    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * (isAlpha() ? 0.8f : 1f);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Alpha", isAlpha());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(ALPHA, tag.getBoolean("Alpha")); // attribute modifiers are saved with the attributes
    }

    /** Packmates without prey stay near their alpha. */
    static class FollowAlphaGoal extends Goal {
        private final DarkGooWolfEntity wolf;
        private DarkGooWolfEntity alpha;
        private int repath;

        FollowAlphaGoal(DarkGooWolfEntity wolf) {
            this.wolf = wolf;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (wolf.isAlpha() || wolf.getTarget() != null || wolf.tickCount % 20 != 0) return false;
            alpha = wolf.nearestAlpha();
            return alpha != null && wolf.distanceToSqr(alpha) > 36;
        }

        @Override
        public boolean canContinueToUse() {
            return alpha != null && alpha.isAlive() && wolf.getTarget() == null && wolf.distanceToSqr(alpha) > 9;
        }

        @Override
        public void start() { repath = 0; }

        @Override
        public void stop() {
            alpha = null;
            wolf.getNavigation().stop();
        }

        @Override
        public void tick() {
            if (--repath <= 0) {
                repath = 10;
                wolf.getNavigation().moveTo(alpha, 1.0);
            }
        }
    }
}
