package com.latexoutbreak.entity;

import com.latexoutbreak.infection.Strain;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/** A fast, agile cat made of white latex. Fragile but quick. */
public class WhiteGooCatEntity extends AbstractLatexBeast {
    public WhiteGooCatEntity(EntityType<? extends Monster> type, Level world) { super(type, world); }

    public static AttributeSupplier.Builder createAttributes() { return beastAttributes(16, 3, 0.34); }

    @Override public Strain strain() { return Strain.WHITE; }
}
