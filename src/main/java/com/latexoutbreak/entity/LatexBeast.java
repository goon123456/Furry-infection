package com.latexoutbreak.entity;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.block.ModBlocks;
import com.latexoutbreak.infection.Infection;
import com.latexoutbreak.infection.Strain;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;

/** Shared behaviour for every latex beast. */
public interface LatexBeast {
    /** The strain this beast spreads. */
    Strain strain();

    /** How much infection one hit adds, before randomness. */
    default int infectionPerHit() { return 10; }

    /** Is the given entity someone this beast wants to attack? */
    static boolean isEnemy(LatexBeast self, LivingEntity target) {
        if (target instanceof Player player) {
            // Players who turned into the same strain are part of the pack.
            return !Infection.isTransformed(player) || Infection.get(player).strain() != self.strain();
        }
        if (target instanceof LatexBeast other) {
            // The dark and white strains are at war. Everyone else keeps to themselves.
            return (self.strain() == Strain.DARK && other.strain() == Strain.WHITE)
                    || (self.strain() == Strain.WHITE && other.strain() == Strain.DARK);
        }
        return true;
    }

    /** Replaces vanilla targeting with latex-beast targeting. */
    static <T extends PathfinderMob & LatexBeast> void setUpTargets(T mob, GoalSelector targetSelector) {
        targetSelector.removeAllGoals(goal -> true);
        targetSelector.addGoal(1, new HurtByTargetGoal(mob));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(mob, Player.class, 10, true, false, t -> isEnemy(mob, t)));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(mob, AbstractVillager.class, 10, true, false, null));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(mob, IronGolem.class, 10, true, false, null));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(mob, Mob.class, 20, true, false,
                t -> t instanceof LatexBeast && isEnemy(mob, t)));
    }

    /** Called after a successful melee hit. */
    static void onHit(Mob mob, LatexBeast self, Entity target) {
        if (target instanceof ServerPlayer player) {
            Infection.infect(player, self.strain(), self.infectionPerHit() + mob.getRandom().nextInt(6));
        }
    }

    /** Dark and white beasts sometimes leave goo puddles behind (gamerule doGooSpread). */
    static void maybeDripGoo(Mob mob, LatexBeast self) {
        if (self.strain() != Strain.DARK && self.strain() != Strain.WHITE) return;
        if (!(mob.level() instanceof ServerLevel world) || mob.isInWater()) return;
        if (mob.getRandom().nextInt(1200) != 0) return;
        if (!world.getGameRules().getBoolean(LatexOutbreak.DO_GOO_SPREAD)) return;
        BlockPos pos = mob.blockPosition();
        BlockState puddle = ModBlocks.puddleFor(self.strain()).defaultBlockState();
        if (world.getBlockState(pos).isAir() && puddle.canSurvive(world, pos)) {
            world.setBlockAndUpdate(pos, puddle);
        }
    }
}
