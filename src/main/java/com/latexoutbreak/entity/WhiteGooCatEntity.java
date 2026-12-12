package com.latexoutbreak.entity;

import com.latexoutbreak.infection.Strain;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.world.World;

/** A fast, agile cat made of white latex. Fragile but quick. */
public class WhiteGooCatEntity extends AbstractLatexBeast {
    public WhiteGooCatEntity(EntityType<? extends HostileEntity> type, World world) { super(type, world); }

    public static DefaultAttributeContainer.Builder createAttributes() { return beastAttributes(16, 3, 0.34); }

    @Override public Strain strain() { return Strain.WHITE; }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.ENTITY_CAT_HISS; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_CAT_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_CAT_DEATH; }
}
