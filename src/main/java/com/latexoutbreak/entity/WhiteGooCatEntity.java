package com.latexoutbreak.entity;

import com.latexoutbreak.infection.Strain;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.world.World;

/** A fast, agile cat made of white latex. Fragile but quick. */
public class WhiteGooCatEntity extends AbstractLatexBeast {
    public WhiteGooCatEntity(EntityType<? extends HostileEntity> type, World world) { super(type, world); }

    public static DefaultAttributeContainer.Builder createAttributes() { return beastAttributes(16, 3, 0.34); }

    @Override public Strain strain() { return Strain.WHITE; }
}
