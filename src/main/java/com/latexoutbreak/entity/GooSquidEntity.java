package com.latexoutbreak.entity;

import com.latexoutbreak.ModSounds;
import com.latexoutbreak.infection.Strain;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

/** A tentacled goo squid from the deep ocean. Its bite and its ink blind you. */
public class GooSquidEntity extends AbstractLatexBeast {
    public GooSquidEntity(EntityType<? extends Monster> type, Level world) {
        super(type, world);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return beastAttributes(22.0, 3.0, 0.26).add(Attributes.FOLLOW_RANGE, 40.0);
    }

    public static boolean canSquidSpawn(EntityType<GooSquidEntity> type, ServerLevelAccessor world, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (world.getDifficulty() == Difficulty.PEACEFUL) return false;
        if (!world.getFluidState(pos).is(FluidTags.WATER)) return false;
        return reason == MobSpawnType.SPAWNER || Monster.isDarkEnoughToSpawn(world, pos, random);
    }

    @Override public Strain strain() { return Strain.SQUID; }
    @Override public int infectionPerHit() { return 9; }
    @Override public boolean aquatic() { return true; }

    @Override
    protected void afterHit(Entity target) {
        if (target instanceof LivingEntity living) living.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0), this);
    }

    /** Squirts a cloud of ink when hurt, blinding whoever hit it. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && this.level() instanceof ServerLevel world) {
            world.sendParticles(ParticleTypes.SQUID_INK, getX(), getY(0.5), getZ(), 40, 0.5, 0.5, 0.5, 0.05);
            if (source.getEntity() instanceof LivingEntity attacker && attacker.distanceToSqr(this) < 36) {
                attacker.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0), this);
            }
        }
        return hurt;
    }

    @Override protected SoundEvent getSwimSound() { return ModSounds.GOO_STEP.get(); }
}
