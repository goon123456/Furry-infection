package com.latexoutbreak.entity;

import com.latexoutbreak.infection.Strain;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.world.World;

/** A hooded goo serpent from jungles, swamps and deserts. Its bite is venomous as well as infectious. */
public class GooSnakeEntity extends AbstractLatexBeast {
    public GooSnakeEntity(EntityType<? extends HostileEntity> type, World world) { super(type, world); }

    public static DefaultAttributeContainer.Builder createAttributes() { return beastAttributes(22, 3, 0.25); }

    @Override public Strain strain() { return Strain.SNAKE; }

    @Override
    protected void afterHit(Entity target) {
        if (target instanceof LivingEntity living) living.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, 80, 0), this);
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.ENTITY_CAT_HISS; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_SILVERFISH_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_SILVERFISH_DEATH; }
    @Override public float getSoundPitch() { return 0.5f; }
}
