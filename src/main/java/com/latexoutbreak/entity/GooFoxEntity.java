package com.latexoutbreak.entity;

import com.latexoutbreak.infection.Strain;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.world.World;

/** A sneaky orange goo fox. Vanishes for a moment after every bite. */
public class GooFoxEntity extends AbstractLatexBeast {
    public GooFoxEntity(EntityType<? extends HostileEntity> type, World world) { super(type, world); }

    public static DefaultAttributeContainer.Builder createAttributes() { return beastAttributes(20, 3, 0.32); }

    @Override public Strain strain() { return Strain.FOX; }

    @Override
    protected void afterHit(Entity target) {
        this.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, 50, 0, false, false));
    }

}
