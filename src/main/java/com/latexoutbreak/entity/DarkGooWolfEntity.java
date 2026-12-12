package com.latexoutbreak.entity;

import com.latexoutbreak.infection.Strain;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.world.World;

/** A pack-hunting wolf made of dark latex. Strong and tough. */
public class DarkGooWolfEntity extends AbstractLatexBeast {
    public DarkGooWolfEntity(EntityType<? extends HostileEntity> type, World world) { super(type, world); }

    public static DefaultAttributeContainer.Builder createAttributes() { return beastAttributes(28, 4, 0.27); }

    @Override public Strain strain() { return Strain.DARK; }
}
