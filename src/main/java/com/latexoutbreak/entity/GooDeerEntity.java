package com.latexoutbreak.entity;

import com.latexoutbreak.infection.Strain;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/** A skittish antlered goo deer. Runs from you, but charges if you get too close. */
public class GooDeerEntity extends AbstractLatexBeast {
    public GooDeerEntity(EntityType<? extends Monster> type, Level world) { super(type, world); }

    public static AttributeSupplier.Builder createAttributes() {
        return beastAttributes(24, 5, 0.3).add(Attributes.ATTACK_KNOCKBACK, 1.5);
    }

    @Override public Strain strain() { return Strain.DEER; }
}
