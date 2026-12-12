package com.latexoutbreak.entity;

import com.latexoutbreak.infection.Strain;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/** A hooded goo serpent from jungles, swamps and deserts. Its bite is venomous as well as infectious. */
public class GooSnakeEntity extends AbstractLatexBeast {
    public GooSnakeEntity(EntityType<? extends Monster> type, Level world) { super(type, world); }

    public static AttributeSupplier.Builder createAttributes() { return beastAttributes(22, 3, 0.25); }

    @Override public Strain strain() { return Strain.SNAKE; }

    @Override
    protected void afterHit(Entity target) {
        if (target instanceof LivingEntity living) living.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 0), this);
    }

}
