package com.latexoutbreak.entity;

import com.latexoutbreak.infection.Strain;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/** A big striped goo tiger that pounces on prey from a distance. */
public class GooTigerEntity extends AbstractLatexBeast {
    public GooTigerEntity(EntityType<? extends Monster> type, Level world) { super(type, world); }

    public static AttributeSupplier.Builder createAttributes() {
        return beastAttributes(36, 7, 0.28).add(Attributes.KNOCKBACK_RESISTANCE, 0.4);
    }

    @Override public Strain strain() { return Strain.TIGER; }
    @Override public int infectionPerHit() { return 12; }

    /** A cat lands on its feet: its own pounces off a ledge shouldn't hurt it. */
    @Override
    protected int calculateFallDamage(float fallDistance, float damageMultiplier) {
        return super.calculateFallDamage(fallDistance, damageMultiplier) - 5;
    }
}
