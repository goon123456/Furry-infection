package com.latexoutbreak.entity;

import com.latexoutbreak.infection.Strain;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A small flying goo bat that lives in caves and swoops down to bite. */
public class GooBatEntity extends AbstractLatexBeast {
    public GooBatEntity(EntityType<? extends Monster> type, Level world) {
        super(type, world);
        this.moveControl = new FlyingMoveControl(this, 20, true) {
            @Override
            public void tick() {
                // Heading for a point straight above or below, the facing is decided by rounding error and the
                // bat spins on the spot. Keep whatever way it was facing.
                boolean vertical = operation == Operation.MOVE_TO
                        && Mth.square(wantedX - mob.getX()) + Mth.square(wantedZ - mob.getZ()) < 0.09;
                float yaw = mob.getYRot();
                super.tick();
                if (vertical) mob.setYRot(yaw);
            }
        };
    }

    public static AttributeSupplier.Builder createAttributes() {
        return beastAttributes(10, 2.5, 0.3).add(Attributes.FLYING_SPEED, 0.7);
    }

    public static boolean canBatSpawn(EntityType<GooBatEntity> type, ServerLevelAccessor world, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (reason == MobSpawnType.SPAWNER) return true;
        return pos.getY() < 50 && !world.canSeeSky(pos) && Monster.checkMonsterSpawnRules(type, world, reason, pos, random);
    }

    @Override public Strain strain() { return Strain.BAT; }
    @Override public int infectionPerHit() { return 6; }

    @Override
    protected PathNavigation createNavigation(Level world) {
        FlyingPathNavigation nav = new FlyingPathNavigation(this, world) {
            /**
             * Flyers skip ahead to any waypoint they can see, and the stock test for "can see" is one thin ray.
             * Next to a one-block gap that ray slips through beside the wall while the bat's body can't, so it
             * aims for a point behind the wall and hangs there. Check that the whole body fits along the line.
             */
            @Override
            protected boolean canMoveDirectly(Vec3 from, Vec3 to) {
                if (!super.canMoveDirectly(from, to)) return false;
                Vec3 step = to.subtract(from);
                int steps = Mth.ceil(step.length() / 0.35);
                AABB box = mob.getBoundingBox();
                for (int i = 1; i <= steps; i++) {
                    if (!level.noCollision(mob, box.move(step.scale(i / (double) steps)))) return false;
                }
                return true;
            }
        };
        nav.setCanOpenDoors(false);
        nav.setCanFloat(true);
        nav.setCanPassDoors(true);
        // Flying searches every direction, so the default budget runs out behind a couple of walls and the bat
        // gives up against the first one.
        nav.setMaxVisitedNodesMultiplier(3f);
        return nav;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.4, true));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomFlyingGoal(this, 1.0));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        initTargets();
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float damageMultiplier, DamageSource damageSource) { return false; }

}
