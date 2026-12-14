package com.latexoutbreak.entity.brain;

import com.latexoutbreak.entity.AbstractLatexBeast;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.pathfinder.AmphibiousNodeEvaluator;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;

/**
 * Route finding for goo creatures. Minecraft's pathfinder does the searching; these tell it two things it doesn't
 * know: that the creature can open wooden doors, and that a tall one can hunch down, so a two-block-high corridor
 * is a way through for it.
 */
public final class BeastNavigation {
    private static int heightOf(Mob mob, int fallback) {
        return mob instanceof AbstractLatexBeast beast ? Mth.floor(beast.pathHeight() + 1f) : fallback;
    }

    public static class Land extends GroundPathNavigation {
        public Land(Mob mob, Level level) {
            super(mob, level);
            setCanOpenDoors(true);
            setCanFloat(true);
        }

        @Override
        protected PathFinder createPathFinder(int maxVisitedNodes) {
            this.nodeEvaluator = new WalkNodeEvaluator() {
                @Override
                public void prepare(PathNavigationRegion region, Mob mob) {
                    super.prepare(region, mob);
                    this.entityHeight = heightOf(mob, this.entityHeight);
                }
            };
            this.nodeEvaluator.setCanPassDoors(true);
            return new PathFinder(this.nodeEvaluator, maxVisitedNodes);
        }
    }

    public static class Sea extends AmphibiousPathNavigation {
        public Sea(Mob mob, Level level) {
            super(mob, level);
            this.nodeEvaluator.setCanOpenDoors(true);
        }

        @Override
        protected PathFinder createPathFinder(int maxVisitedNodes) {
            this.nodeEvaluator = new AmphibiousNodeEvaluator(false) {
                @Override
                public void prepare(PathNavigationRegion region, Mob mob) {
                    super.prepare(region, mob);
                    this.entityHeight = heightOf(mob, this.entityHeight);
                }
            };
            this.nodeEvaluator.setCanPassDoors(true);
            return new PathFinder(this.nodeEvaluator, maxVisitedNodes);
        }
    }

    private BeastNavigation() { }
}
