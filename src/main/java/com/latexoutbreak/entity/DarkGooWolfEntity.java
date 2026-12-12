package com.latexoutbreak.entity;

import com.latexoutbreak.infection.Strain;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/** A pack-hunting wolf made of dark latex. Strong and tough. */
public class DarkGooWolfEntity extends AbstractLatexBeast {
    public DarkGooWolfEntity(EntityType<? extends Monster> type, Level world) { super(type, world); }

    public static AttributeSupplier.Builder createAttributes() { return beastAttributes(28, 4, 0.27); }

    @Override public Strain strain() { return Strain.DARK; }
}
