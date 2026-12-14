package com.latexoutbreak.entity.brain;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * What a goo creature can see. Unlike a vanilla monster it has eyes in the front of its head: it looks down a cone,
 * sees further in the light than in the dark, and takes a moment to be sure of what it's looking at. Something that
 * stays low, stays in the dark or stays behind it can get very close.
 */
public final class Senses {
    /** Anything this close is noticed whichever way the creature faces: it feels you there. */
    public static final double PRESENCE = 2.6;
    /** ...unless you're sneaking, when you have to all but touch it. */
    public static final double PRESENCE_SNEAKING = 1.1;

    /**
     * How quickly {@code mob} is noticing {@code target} right now: the share of full awareness gained per tick.
     * Zero means it can't perceive the target at all.
     *
     * @param halfFov half the width of the creature's field of view, in degrees
     * @param alert   true while it's already hunting or searching: wider view, quicker to be sure
     */
    public static float notice(Mob mob, LivingEntity target, float halfFov, double sightScale, boolean alert) {
        if (target.level() != mob.level()) return 0;
        double dist = mob.distanceTo(target);
        boolean sneaking = target.isCrouching();

        double range = mob.getAttributeValue(Attributes.FOLLOW_RANGE) * sightScale * target.getVisibilityPercent(mob);
        if (sneaking) range *= 0.55;
        // Their eyes are good in the dark, not perfect: full range in daylight, under half of it in pitch black.
        int light = target.level().getMaxLocalRawBrightness(target.blockPosition());
        range *= Mth.lerp(light / 15f, 0.42f, 1f);
        if (target.isCurrentlyGlowing()) range = Math.max(range, 24);

        double presence = sneaking ? PRESENCE_SNEAKING : PRESENCE;
        if (alert) presence += 1.0;
        boolean felt = dist <= presence;
        if (!felt && dist > range) return 0;

        float edge = 1;
        if (!felt) {
            Vec3 look = mob.getViewVector(1f);
            Vec3 to = target.getEyePosition().subtract(mob.getEyePosition());
            double len = to.length();
            if (len < 1e-3) return 1;
            double angle = Math.toDegrees(Math.acos(Mth.clamp(look.dot(to) / len, -1, 1)));
            double fov = alert ? Math.min(180, halfFov * 1.4) : halfFov;
            if (angle > fov) return 0;
            // the corner of the eye is slower to make things out
            edge = (float) Mth.clamp(1.25 - 0.75 * angle / fov, 0.5, 1);
        }
        if (!mob.getSensing().hasLineOfSight(target)) return 0;
        if (felt) return 0.34f;

        // Close and in plain view: half a second. At the edge of their sight: three or four seconds.
        float near = (float) Mth.clamp(1 - dist / range, 0, 1);
        float rate = Mth.lerp(near * near, 0.014f, 0.12f) * edge;
        if (target.isSprinting()) rate *= 1.6f;
        else if (sneaking && target.getDeltaMovement().horizontalDistanceSqr() < 1e-4) rate *= 0.6f;
        if (alert) rate *= 3f;
        return rate;
    }

    /** Can {@code mob} see {@code target} well enough to keep after it mid-chase? Chasers don't need to be sure. */
    public static boolean keepsSight(Mob mob, LivingEntity target, float halfFov, double sightScale) {
        return notice(mob, target, halfFov, sightScale, true) > 0;
    }

    private Senses() { }
}
