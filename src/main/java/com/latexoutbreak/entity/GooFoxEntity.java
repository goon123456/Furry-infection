package com.latexoutbreak.entity;

import com.latexoutbreak.infection.Strain;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/** A sneaky orange goo fox. Vanishes for a moment after every bite. */
public class GooFoxEntity extends AbstractLatexBeast {
    public GooFoxEntity(EntityType<? extends Monster> type, Level world) { super(type, world); }

    public static AttributeSupplier.Builder createAttributes() { return beastAttributes(20, 3, 0.32); }

    @Override public Strain strain() { return Strain.FOX; }

    @Override
    protected void afterHit(Entity target) {
        this.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 50, 0, false, false));
    }

}
