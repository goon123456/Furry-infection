package com.latexoutbreak.entity;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.block.ModBlocks;
import com.latexoutbreak.infection.Infection;
import com.latexoutbreak.infection.Strain;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.GoalSelector;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

/** Shared behaviour for every latex beast. */
public interface LatexBeast {
    Strain strain();

    /** How much infection one hit adds, before randomness. */
    default int infectionPerHit() { return 10; }

    /** Is the given entity someone this beast wants to attack? */
    static boolean isEnemy(LatexBeast self, LivingEntity target) {
        if (target instanceof PlayerEntity player) {
            // Players who turned into the same strain are part of the pack.
            return !(Infection.isTransformed(player) && Infection.get(player).strain() == self.strain());
        }
        if (target instanceof LatexBeast other) {
            // Rival strains fight. Sharks stay out of land feuds.
            return other.strain() != self.strain()
                    && self.strain() != Strain.SHARK && other.strain() != Strain.SHARK;
        }
        return true;
    }

    /** Replaces the vanilla zombie targeting with latex-beast targeting. */
    static <T extends PathAwareEntity & LatexBeast> void setUpTargets(T mob, GoalSelector targetSelector) {
        targetSelector.clear(goal -> true);
        targetSelector.add(1, new RevengeGoal(mob));
        targetSelector.add(2, new ActiveTargetGoal<>(mob, PlayerEntity.class, 10, true, false, t -> isEnemy(mob, t)));
        targetSelector.add(3, new ActiveTargetGoal<>(mob, MerchantEntity.class, 10, true, false, null));
        targetSelector.add(3, new ActiveTargetGoal<>(mob, IronGolemEntity.class, 10, true, false, null));
        targetSelector.add(4, new ActiveTargetGoal<>(mob, MobEntity.class, 20, true, false,
                t -> t instanceof LatexBeast && isEnemy(mob, t)));
    }

    /** Called after a successful melee hit. */
    static void onHit(MobEntity mob, LatexBeast self, Entity target) {
        if (target instanceof ServerPlayerEntity player) {
            Infection.infect(player, self.strain(), self.infectionPerHit() + mob.getRandom().nextInt(6));
        }
    }

    /** Beasts sometimes leave goo puddles behind (gamerule doGooSpread). */
    static void maybeDripGoo(MobEntity mob, LatexBeast self) {
        if (!(mob.getWorld() instanceof ServerWorld world)) return;
        if (self.strain() == Strain.SHARK || mob.isTouchingWater()) return;
        if (mob.getRandom().nextInt(1200) != 0) return;
        if (!world.getGameRules().getBoolean(LatexOutbreak.DO_GOO_SPREAD)) return;
        BlockPos pos = mob.getBlockPos();
        BlockState puddle = ModBlocks.puddleFor(self.strain()).getDefaultState();
        if (world.getBlockState(pos).isAir() && puddle.canPlaceAt(world, pos)) {
            world.setBlockState(pos, puddle);
        }
    }
}
