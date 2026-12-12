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

    /** True while this beast is creeping low after prey (the stalker's crouch). */
    default boolean isStalking() { return false; }

    /** Beasts that can crouch and stalk. */
    interface Stalker {
        void setStalking(boolean stalking);
    }

    /** True while this beast is disguised (the ambusher lying flat as a harmless-looking puddle). */
    default boolean isDisguised() { return false; }

    /** Dark and white goo are at war: the two factions attack and absorb each other on sight. */
    static boolean rivals(Strain a, Strain b) {
        return (a == Strain.DARK && b == Strain.WHITE) || (a == Strain.WHITE && b == Strain.DARK);
    }

    /** Is the given entity someone this beast wants to attack? */
    static boolean isEnemy(LatexBeast self, LivingEntity target) {
        if (target instanceof Player player) {
            // Players who turned into the same strain are part of the pack.
            // Hybrids count as kin to both of their strains.
            return !Infection.isTransformed(player) || !Infection.get(player).has(self.strain());
        }
        if (target instanceof LatexBeast other) {
            // The dark and white strains are at war. Everyone else keeps to themselves.
            return rivals(self.strain(), other.strain());
        }
        return true;
    }

    /** Replaces vanilla targeting with latex-beast targeting. */
    static <T extends PathfinderMob & LatexBeast> void setUpTargets(T mob, GoalSelector targetSelector) {
        targetSelector.removeAllGoals(goal -> true);
        targetSelector.addGoal(1, new HurtByTargetGoal(mob));
        // Hunters remember prey that ducks out of sight for 10 seconds, long enough to find a way round (or a vent).
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(mob, Player.class, 10, true, false, t -> isEnemy(mob, t))
                .setUnseenMemoryTicks(200));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(mob, AbstractVillager.class, 10, true, false, null)
                .setUnseenMemoryTicks(200));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(mob, IronGolem.class, 10, true, false, null));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(mob, Mob.class, 20, true, false,
                t -> t instanceof LatexBeast && isEnemy(mob, t)));
    }

    /** Called after a successful melee hit. */
    static void onHit(Mob mob, LatexBeast self, Entity target) {
        if (target instanceof ServerPlayer player) {
            int amount = self.infectionPerHit() + mob.getRandom().nextInt(6);
            if (mob instanceof AbstractLatexBeast beast && beast.isJuvenile()) amount /= 2;
            Infection.infect(player, self.strain(), amount);
        }
    }

    /** Dark and white beasts sometimes leave goo puddles behind (gamerule doGooSpread). */
    static void maybeDripGoo(Mob mob, LatexBeast self) {
        if (self.strain() != Strain.DARK && self.strain() != Strain.WHITE) return;
        if (!(mob.level() instanceof ServerLevel world) || mob.isInWater()) return;
        boolean drip = mob.getRandom().nextInt(1200) == 0;
        boolean seed = mob.getRandom().nextInt(6000) == 0;
        if (!drip && !seed) return;
        if (!world.getGameRules().getBoolean(LatexOutbreak.DO_GOO_SPREAD)) return;
        if (mob instanceof AbstractLatexBeast beast && beast.isJuvenile()) return;
        BlockPos pos = mob.blockPosition();
        if (!world.getBlockState(pos).isAir()) return;
        if (seed) {
            // Deep in the dark, adults seed new nests: a crystal that will one day hatch another of their kind.
            BlockState crystal = ModBlocks.crystalFor(self.strain()).defaultBlockState();
            boolean dark = world.getBrightness(net.minecraft.world.level.LightLayer.SKY, pos) <= 4
                    && world.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, pos) <= 9;
            if (dark && crystal.canSurvive(world, pos) && nearbyCrystals(world, pos) < 6) world.setBlockAndUpdate(pos, crystal);
            return;
        }
        BlockState puddle = ModBlocks.puddleFor(self.strain()).defaultBlockState();
        if (puddle.canSurvive(world, pos)) world.setBlockAndUpdate(pos, puddle);
    }

    private static int nearbyCrystals(ServerLevel world, BlockPos center) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-6, -3, -6), center.offset(6, 3, 6))) {
            if (world.getBlockState(p).getBlock() instanceof com.latexoutbreak.block.GooCrystalBlock) n++;
        }
        return n;
    }
}
