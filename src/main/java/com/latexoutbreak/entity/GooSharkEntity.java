package com.latexoutbreak.entity;

import com.latexoutbreak.ModSounds;
import com.latexoutbreak.infection.Strain;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

/** A latex shark-person that hunts in oceans and rivers, by day as well as by night. Fast in the water, slower ashore. */
public class GooSharkEntity extends AbstractLatexBeast {
    public GooSharkEntity(EntityType<? extends Monster> type, Level world) {
        super(type, world);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return beastAttributes(24.0, 5.0, 0.26).add(Attributes.FOLLOW_RANGE, 40.0);
    }

    public static boolean canSharkSpawn(EntityType<GooSharkEntity> type, ServerLevelAccessor world, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (world.getDifficulty() == Difficulty.PEACEFUL) return false;
        if (!world.getFluidState(pos).is(FluidTags.WATER)) return false;
        return reason == MobSpawnType.SPAWNER || Monster.isDarkEnoughToSpawn(world, pos, random);
    }

    @Override public Strain strain() { return Strain.SHARK; }
    @Override public int infectionPerHit() { return 12; }
    @Override public boolean aquatic() { return true; }

    @Override protected SoundEvent getSwimSound() { return ModSounds.GOO_STEP.get(); }
}
