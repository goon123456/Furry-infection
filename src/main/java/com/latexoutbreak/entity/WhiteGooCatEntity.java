package com.latexoutbreak.entity;

import com.latexoutbreak.entity.ai.StalkGoal;
import com.latexoutbreak.infection.Strain;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/**
 * A sleek cat made of white latex. Agile, and a stalker: it only creeps closer while you watch it,
 * and rushes you the moment you look away.
 */
public class WhiteGooCatEntity extends AbstractLatexBeast {
    public WhiteGooCatEntity(EntityType<? extends Monster> type, Level world) { super(type, world); }

    public static AttributeSupplier.Builder createAttributes() { return beastAttributes(16, 3, 0.34); }

    @Override public Strain strain() { return Strain.WHITE; }

    @Override
    protected void initAttackGoals() {
        this.goalSelector.addGoal(1, new StalkGoal<>(this));
        super.initAttackGoals();
    }
}
