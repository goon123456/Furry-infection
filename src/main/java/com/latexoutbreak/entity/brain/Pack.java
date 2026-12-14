package com.latexoutbreak.entity.brain;

import com.latexoutbreak.entity.AbstractLatexBeast;
import com.latexoutbreak.entity.LatexBeast;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Hunting together. A creature that spots prey calls out, and others in earshot come. When several are after the
 * same prey they don't queue up behind it: one drives straight at it, others swing round its sides, and a spare
 * one goes for where it's running to.
 */
public final class Pack {
    public enum Role { DIRECT, LEFT, RIGHT, CUT_OFF }

    /** How far a call carries to its own kind. Other strains only prick up their ears closer in. */
    public static final double CALL_RANGE = 24, STRANGER_RANGE = 14;

    private static List<AbstractLatexBeast> others(AbstractLatexBeast mob, Vec3 around, double range) {
        return mob.level().getEntitiesOfClass(AbstractLatexBeast.class, mob.getBoundingBox().move(around.subtract(mob.position())).inflate(range),
                o -> o != mob && o.isAlive() && o.brain() != null && !o.isDisguised() && !LatexBeast.rivals(o.strain(), mob.strain()));
    }

    /** It has just spotted prey: tell the others. */
    static void call(BeastBrain caller, LivingEntity prey) {
        if (caller.callCooldown > 0 || !caller.style.calls(caller)) return;
        caller.callCooldown = 240;
        AbstractLatexBeast mob = caller.mob;
        caller.style.announce(caller, prey);
        for (AbstractLatexBeast other : others(mob, mob.position(), CALL_RANGE)) {
            BeastBrain brain = other.brain();
            if (brain.state() == BeastBrain.State.CHASE || !brain.isPrey(prey) || !brain.style.answersCalls(brain)) continue;
            boolean kin = other.strain() == mob.strain();
            double dist = other.distanceTo(mob);
            if (kin && (brain.style.packMind() || dist < 10 || other.getSensing().hasLineOfSight(prey))) {
                if (brain.style.wantsPrey(brain, prey) || brain.style.packMind()) brain.adopt(prey);
            } else if (kin) {
                brain.investigate(prey.position(), true, 1f);
            } else if (dist < STRANGER_RANGE) {
                brain.investigate(mob.position(), false, 0.6f);
            }
        }
    }

    /** It has been hurt: its own kind nearby come to see what did it. */
    static void alarm(BeastBrain victim, LivingEntity attacker) {
        AbstractLatexBeast mob = victim.mob;
        for (AbstractLatexBeast other : others(mob, mob.position(), 16)) {
            BeastBrain brain = other.brain();
            if (other.strain() != mob.strain() || brain.state() == BeastBrain.State.CHASE || !brain.style.answersCalls(brain)) continue;
            if (other.getSensing().hasLineOfSight(attacker) && brain.isPrey(attacker)) brain.adopt(attacker);
            else brain.investigate(mob.position(), true, 1f);
        }
    }

    /** One of them has been shot: the ones beside it, after the same prey, know they're being shot at too. */
    static void underFire(BeastBrain victim, LivingEntity shooter) {
        AbstractLatexBeast mob = victim.mob;
        for (AbstractLatexBeast other : others(mob, mob.position(), 8)) other.brain().shotAt(shooter);
    }

    /** Works out this creature's place among everything hunting the same prey. */
    static Role role(BeastBrain brain, LivingEntity prey) {
        AbstractLatexBeast mob = brain.mob;
        brain.packFrom = null;
        if (!brain.style.flanks()) return Role.DIRECT;
        List<AbstractLatexBeast> hunters = new ArrayList<>(others(mob, prey.position(), 24));
        hunters.removeIf(o -> o.brain().state() != BeastBrain.State.CHASE || o.brain().prey() != prey || !o.brain().style.flanks());
        if (hunters.isEmpty()) return Role.DIRECT;
        hunters.add(mob);
        // The nearest one drives straight in.
        hunters.sort(Comparator.<AbstractLatexBeast>comparingDouble(o -> o.distanceToSqr(prey)).thenComparingInt(AbstractLatexBeast::getId));
        AbstractLatexBeast lead = hunters.get(0);
        if (lead == mob) return Role.DIRECT;
        Vec3 from = new Vec3(lead.getX() - prey.getX(), 0, lead.getZ() - prey.getZ());
        if (from.lengthSqr() < 0.01) return Role.DIRECT;
        Vec3 u = from.normalize();
        brain.packFrom = u;
        // The rest fan out: whoever is furthest to each side takes that side, and one in the middle circles behind.
        List<AbstractLatexBeast> rest = hunters.subList(1, hunters.size());
        rest.sort(Comparator.<AbstractLatexBeast>comparingDouble(o -> side(u, prey, o)).thenComparingInt(AbstractLatexBeast::getId));
        int i = rest.indexOf(mob), n = rest.size();
        if (n >= 3 && i == n / 2) return Role.CUT_OFF;
        return i < (n + 1) / 2 ? Role.RIGHT : Role.LEFT;
    }

    /** Which side of the lead's line of attack a hunter is on: negative right, positive left. */
    private static double side(Vec3 u, LivingEntity prey, AbstractLatexBeast o) {
        double x = o.getX() - prey.getX(), z = o.getZ() - prey.getZ();
        return u.x * z - u.z * x;
    }

    private static Vec3 turn(Vec3 v, double degrees) {
        double r = Math.toRadians(degrees), c = Math.cos(r), s = Math.sin(r);
        return new Vec3(v.x * c - v.z * s, 0, v.x * s + v.z * c);
    }

    /** Where a flanker should get to before it closes in, or null if there's nowhere to stand there. */
    static @Nullable Vec3 post(BeastBrain brain, LivingEntity prey, Role role) {
        Vec3 u = brain.packFrom;
        if (u == null) return null;
        Vec3 heading = new Vec3(brain.heading().x, 0, brain.heading().z);
        Vec3 offset = switch (role) {
            case LEFT -> turn(u, 105).scale(5);
            case RIGHT -> turn(u, -105).scale(5);
            case CUT_OFF -> heading.lengthSqr() > 0.0025 ? heading.normalize().scale(6) : u.scale(-5.5);
            case DIRECT -> Vec3.ZERO;
        };
        return Search.settle(brain.mob, BlockPos.containing(prey.position().add(offset)));
    }

    private Pack() { }
}
