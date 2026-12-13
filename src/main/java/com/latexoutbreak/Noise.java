package com.latexoutbreak;

import com.latexoutbreak.entity.LatexBeast;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

/** Loud things (gunfire, voices) draw the infected: creatures within earshot that aren't busy come after the source. */
public final class Noise {
    /** Alerts creatures within {@code radius} blocks of {@code source}. Call on the server thread. */
    public static void alert(LivingEntity source, double radius) {
        if (radius <= 0 || source.level().isClientSide() || !source.isAlive()) return;
        if (source instanceof Player p && (p.isCreative() || p.isSpectator())) return;
        double r2 = radius * radius;
        for (Mob mob : source.level().getEntitiesOfClass(Mob.class, source.getBoundingBox().inflate(radius),
                m -> m instanceof LatexBeast beast && m.isAlive() && !beast.isDisguised() && LatexBeast.isEnemy(beast, source))) {
            if (mob.getTarget() == null && mob.distanceToSqr(source) <= r2) mob.setTarget(source);
        }
    }

    private Noise() { }
}
