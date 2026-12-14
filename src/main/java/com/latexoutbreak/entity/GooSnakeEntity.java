package com.latexoutbreak.entity;

import com.latexoutbreak.ModSounds;
import com.latexoutbreak.infection.Infection;
import com.latexoutbreak.infection.Strain;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A hooded goo serpent from jungles, swamps and deserts. Its bite is venomous as well as infectious.
 * An ambusher: when it has nothing to hunt it finds a spot where people walk, flattens itself into what looks like
 * a harmless puddle of goo, and springs up at whoever steps on it.
 */
public class GooSnakeEntity extends AbstractLatexBeast {
    private static final EntityDataAccessor<Boolean> HIDDEN = SynchedEntityData.defineId(GooSnakeEntity.class, EntityDataSerializers.BOOLEAN);
    /** How close (in blocks, horizontally) prey has to come before the puddle springs. */
    private static final double TRIGGER_RANGE = 1.6;
    private int hideCooldown = 100;

    public GooSnakeEntity(EntityType<? extends Monster> type, Level world) { super(type, world); }

    public static AttributeSupplier.Builder createAttributes() { return beastAttributes(22, 3, 0.25); }

    @Override public Strain strain() { return Strain.SNAKE; }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(HIDDEN, false);
    }

    public boolean isHidden() { return entityData.get(HIDDEN); }
    @Override public boolean isDisguised() { return isHidden(); }

    public void setHidden(boolean hidden) {
        if (hidden != isHidden()) com.latexoutbreak.anim.BeastActions.play(this, hidden ? com.latexoutbreak.anim.BeastAction.MELT : com.latexoutbreak.anim.BeastAction.SPRING);
        entityData.set(HIDDEN, hidden);
        if (hidden) {
            getNavigation().stop();
            setTarget(null);
        }
    }

    @Override
    protected void afterHit(Entity target) {
        if (target instanceof LivingEntity living) living.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 0), this);
    }

    // A hidden snake doesn't think, move or make noise: it just waits.
    @Override protected boolean isImmobile() { return super.isImmobile() || isHidden(); }
    @Override public boolean isPushable() { return !isHidden() && super.isPushable(); }
    @Override protected SoundEvent getAmbientSound() { return isHidden() ? null : super.getAmbientSound(); }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel world)) return;
        if (isHidden()) {
            setDeltaMovement(new Vec3(0, getDeltaMovement().y, 0));
            LivingEntity prey = findPrey(world);
            if (prey != null) spring(prey);
            return;
        }
        if (hideCooldown > 0) hideCooldown--;
    }

    /** Melts into a puddle where it is, if it's able to just now. Its brain picks the place. */
    public boolean tryHide() {
        if (isHidden()) return true;
        if (hideCooldown > 60) hideCooldown = 60; // settling in doesn't take long
        if (hideCooldown > 0 || getTarget() != null || !onGround() || isInWater()) return false;
        setHidden(true);
        return true;
    }

    private LivingEntity findPrey(ServerLevel world) {
        AABB box = getBoundingBox().inflate(TRIGGER_RANGE, 1.0, TRIGGER_RANGE);
        for (LivingEntity e : world.getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && e != this)) {
            if (e instanceof Player p && (p.isCreative() || p.isSpectator() || !LatexBeast.isEnemy(this, p))) continue;
            if (!(e instanceof Player) && !(e instanceof AbstractVillager)) continue;
            return e;
        }
        return null;
    }

    /** Bursts out of the puddle at the prey. */
    private void spring(LivingEntity prey) {
        setHidden(false);
        hideCooldown = 400;
        setTarget(prey);
        Vec3 dir = new Vec3(prey.getX() - getX(), 0, prey.getZ() - getZ());
        dir = dir.lengthSqr() < 1e-4 ? Vec3.ZERO : dir.normalize().scale(0.4);
        setDeltaMovement(dir.x, 0.55, dir.z);
        playSound(ModSounds.voice(strain()).call(), 1.3f, 1.1f);
        if (level() instanceof ServerLevel world) {
            world.sendParticles(Infection.particleFor(strain()), getX(), getY(0.2), getZ(), 25, 0.5, 0.1, 0.5, 0.05);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && isHidden() && !level().isClientSide) {
            setHidden(false);
            hideCooldown = 400;
        }
        return hurt;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Hidden", isHidden());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(HIDDEN, tag.getBoolean("Hidden"));
    }
}
