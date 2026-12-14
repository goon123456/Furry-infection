package com.latexoutbreak.entity.brain;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Steering for the sea strains: they swim freely up, down and sideways in water, and walk like anything else on land. */
public class SeaMoveControl extends BeastMoveControl {
    /** Swimming thrust per unit of walking speed. Tuned so a hunting shark is a little faster than a sprint-swimming player. */
    private static final float THRUST = 0.105f;

    public SeaMoveControl(Mob mob) {
        super(mob);
    }

    @Override
    public void tick() {
        if (!mob.isInWater()) {
            mob.setYya(0);
            super.tick();
            return;
        }
        if (operation != Operation.MOVE_TO || mob.getNavigation().isDone()) {
            mob.setSpeed(0);
            mob.setXxa(0);
            mob.setYya(0);
            mob.setZza(0);
            return;
        }
        double dx = wantedX - mob.getX(), dy = wantedY - mob.getY(), dz = wantedZ - mob.getZ();
        if (dx * dx + dy * dy + dz * dz < 2.5e-7) {
            mob.setZza(0);
            return;
        }
        double flat = Math.sqrt(dx * dx + dz * dz);
        if (flat > 0.3) {
            float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90f;
            mob.setYRot(rotlerp(mob.getYRot(), yaw, 12f));
            mob.yBodyRot = mob.getYRot();
        }
        double len = Math.sqrt(flat * flat + dy * dy);
        float speed = (float) (speedModifier * mob.getAttributeValue(Attributes.MOVEMENT_SPEED));
        mob.setSpeed(speed * THRUST);
        mob.setZza((float) (flat / len));
        mob.setYya((float) (dy / len));
    }
}
