package com.latexoutbreak.entity.brain;

import com.latexoutbreak.ModSounds;
import com.latexoutbreak.anim.BeastAction;
import com.latexoutbreak.anim.BeastActions;
import com.latexoutbreak.entity.AbstractLatexBeast;
import com.latexoutbreak.entity.DarkGooWolfEntity;
import com.latexoutbreak.entity.GooDragonEntity;
import com.latexoutbreak.entity.GooSnakeEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * How one strain hunts. Every goo creature shares the same {@link BeastBrain}: the same senses, the same way of
 * losing and looking for prey. What differs is this: how sharp those senses are, and what it does once it's after
 * you. The base class is a plain runner and biter; each strain below overrides what makes it itself.
 */
public class Style {
    public static Style of(AbstractLatexBeast beast) {
        return switch (beast.strain()) {
            case DARK -> new Wolf();
            case WHITE -> new Cat();
            case FOX -> new Fox();
            case TIGER -> new Tiger();
            case DRAGON -> new Dragon();
            case BAT -> new Bat();
            case SNAKE -> new Snake();
            case SHARK -> new Shark();
            case SQUID -> new Squid();
            case DEER -> new Deer();
            default -> new Style();
        };
    }

    // ---- senses and temperament ---------------------------------------------------------------

    /** Half the width of its field of view, in degrees. */
    public float halfFov() { return 80; }
    /** Multiplies how far it sees. */
    public double sight() { return 1; }
    /** Multiplies how far sounds carry to it. */
    public double hearing() { return 1; }
    /** Out of sight for this many ticks it still knows exactly where you are. */
    public int trackTicks() { return 40; }
    /** Out of sight for this many ticks and it has lost you. */
    public int loseTicks() { return 160; }
    /** How long it searches before giving up. */
    public int searchTicks() { return 700; }
    public double chaseSpeed() { return 1.15; }
    public double searchSpeed() { return 1.0; }
    public double patrolSpeed() { return 0.75; }
    /** The widest gap it will jump, in blocks. */
    public double leapRange() { return 3; }
    /** How often it chooses to lie in wait rather than patrol. */
    public float ambushChance() { return 0.3f; }
    /** Extra liking for an ambush spot. */
    public double ambushBonus(BeastBrain brain, BlockPos pos) { return 0; }
    /** Takes a place in a group hunt (flanking, cutting off). */
    public boolean flanks() { return true; }
    /** Shares prey with its own kind the moment one of them sees it, wherever they are. */
    public boolean packMind() { return false; }
    public boolean calls(BeastBrain brain) { return true; }
    public boolean answersCalls(BeastBrain brain) { return true; }
    /** Goes to look when it hears something. */
    public boolean investigates(BeastBrain brain) { return true; }
    /**
     * Gets out of the line of fire when it's shot at (see {@link Cover}). The heavy ones that shrug off bullets
     * keep coming until they're badly hurt.
     */
    public boolean usesCover(BeastBrain brain) {
        AbstractLatexBeast mob = brain.mob;
        if (mob.isInWater()) return false;
        return mob.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) < 0.35 || mob.getHealth() < mob.getMaxHealth() * 0.5f;
    }
    /** Having seen this, does it attack? */
    public boolean wantsPrey(BeastBrain brain, LivingEntity candidate) { return true; }

    // ---- events -------------------------------------------------------------------------------

    /** The cry it gives when it spots prey. */
    public void announce(BeastBrain brain, LivingEntity prey) {
        brain.mob.playSound(ModSounds.voice(brain.mob.strain()).call(), 1.5f, 1f);
    }

    public void onSpot(BeastBrain brain, LivingEntity prey) { }
    public void onHit(BeastBrain brain, LivingEntity prey) { }
    public void onHurt(BeastBrain brain, LivingEntity attacker) { }
    /** Lost its prey. Return true if this handled it; false lets it search. */
    public boolean onLost(BeastBrain brain) { return false; }
    /** Its own idea of idling. Return true if it did something this tick. */
    public boolean idle(BeastBrain brain) { return false; }
    public void startLurking(BeastBrain brain) { }
    public void stopLurking(BeastBrain brain) { }
    public boolean keepLurking(BeastBrain brain) { return true; }

    // ---- the hunt -----------------------------------------------------------------------------

    /** Called every tick of a chase. {@code knows}: it can see the prey, or lost sight only a moment ago. */
    public void pursue(BeastBrain brain, LivingEntity prey, boolean knows) {
        melee(brain, prey, knows, chaseSpeed());
    }

    /** Run at it, taking its place in the pack, and bite when in reach. */
    protected final void melee(BeastBrain brain, LivingEntity prey, boolean knows, double speed) {
        if (!knows) {
            brain.goToLastKnown(speed);
            return;
        }
        brain.moves.goTo(brain.approach(prey), speed);
        brain.mob.getLookControl().setLookAt(prey, 30f, 30f);
        diveAfter(brain, prey);
        brain.tryAttack(prey);
    }

    /** Land creatures floating above prey that's under water go down after it, for as long as their breath lasts. */
    protected static void diveAfter(BeastBrain brain, LivingEntity prey) {
        AbstractLatexBeast mob = brain.mob;
        if (mob.aquatic() || !mob.isInWater() || !prey.isInWater()) return;
        double dx = prey.getX() - mob.getX(), dz = prey.getZ() - mob.getZ();
        if (prey.getY(0.5) < mob.getY() + 0.2 && dx * dx + dz * dz < 36) brain.moves.dive(prey.position().add(0, prey.getBbHeight() * 0.4, 0));
    }

    protected static double flatDistance(LivingEntity a, LivingEntity b) {
        return Math.sqrt(Mth.square(a.getX() - b.getX()) + Mth.square(a.getZ() - b.getZ()));
    }

    /** Throws the creature at its prey. */
    protected static void lunge(AbstractLatexBeast mob, LivingEntity prey, double perBlock, double max, double up, float pitch) {
        Vec3 dir = new Vec3(prey.getX() - mob.getX(), 0, prey.getZ() - mob.getZ());
        if (dir.lengthSqr() < 1e-4) return;
        double strength = Math.min(max, dir.length() * perBlock);
        dir = dir.normalize();
        mob.setDeltaMovement(dir.x * strength, up, dir.z * strength);
        mob.hasImpulse = true;
        mob.getNavigation().stop();
        mob.getLookControl().setLookAt(prey);
        mob.playSound(ModSounds.voice(mob.strain()).call(), 1.1f, pitch);
        BeastActions.play(mob, BeastAction.LUNGE);
    }

    /** Is the player looking roughly towards this mob, with nothing in the way? */
    public static boolean isWatchedBy(LivingEntity mob, Player player) {
        Vec3 look = player.getViewVector(1f).normalize();
        Vec3 to = mob.getEyePosition().subtract(player.getEyePosition());
        double d = to.length();
        if (d < 1e-3) return true;
        return look.dot(to.scale(1 / d)) > 0.55 && player.hasLineOfSight(mob);
    }

    /** A place to fall back to, away from something. */
    protected static @Nullable Vec3 away(AbstractLatexBeast mob, LivingEntity from, int radius) {
        return LandRandomPos.getPosAway(mob, radius, 5, from.position());
    }

    // ===========================================================================================

    /**
     * Dark wolves hunt as a pack. What one sees they all know; they hold a scent longer than anything else, and
     * with nothing to hunt the pack keeps together round its alpha.
     */
    static class Wolf extends Style {
        @Override public boolean packMind() { return true; }
        @Override public int trackTicks() { return 60; }
        @Override public int loseTicks() { return 240; }
        @Override public int searchTicks() { return 900; }

        @Override
        public void announce(BeastBrain brain, LivingEntity prey) {
            if (brain.mob instanceof DarkGooWolfEntity wolf && wolf.isAlpha()) return; // the alpha's howl is its own
            brain.mob.playSound(ModSounds.voice(brain.mob.strain()).call(), 1.6f, 1.05f);
            BeastActions.play(brain.mob, BeastAction.HOWL);
        }

        @Override
        public boolean idle(BeastBrain brain) {
            if (!(brain.mob instanceof DarkGooWolfEntity wolf) || wolf.isAlpha() || brain.idle().guarding()) return false;
            DarkGooWolfEntity alpha = wolf.nearestAlpha();
            if (alpha == null || wolf.distanceToSqr(alpha) < 49) return false;
            brain.moves.goTo(alpha.position(), 1.0);
            return true;
        }
    }

    /**
     * The white cat is a stalker. While you watch it, it only creeps. Look away and it runs at you, and from a few
     * blocks off it springs.
     */
    static class Cat extends Style {
        private static final double CREEP = 0.15, RUSH = 1.4;
        private int lungeCooldown;

        @Override public float halfFov() { return 95; }
        @Override public float ambushChance() { return 0.45f; }
        @Override public boolean flanks() { return false; }

        @Override
        public void pursue(BeastBrain brain, LivingEntity prey, boolean knows) {
            AbstractLatexBeast mob = brain.mob;
            if (lungeCooldown > 0) lungeCooldown--;
            double d = mob.distanceTo(prey);
            if (!knows || !(prey instanceof Player player) || d < 2.5) {
                mob.setStalking(false);
                melee(brain, prey, knows, chaseSpeed());
                return;
            }
            mob.setStalking(true);
            mob.getLookControl().setLookAt(prey, 30f, 30f);
            boolean watched = isWatchedBy(mob, player);
            if (!watched && lungeCooldown == 0 && mob.onGround() && d < 9 && d > 3 && brain.seesPrey()) {
                lunge(mob, prey, 0.17, 1.3, 0.42, 1.25f);
                lungeCooldown = 50;
                return;
            }
            brain.moves.goTo(prey.position(), watched ? CREEP : RUSH);
            diveAfter(brain, prey);
        }
    }

    /** The fox bites, vanishes, and comes at you again from somewhere else. */
    static class Fox extends Style {
        private int slip;
        private @Nullable Vec3 slipTo;

        @Override public float halfFov() { return 90; }
        @Override public double hearing() { return 1.3; }
        @Override public float ambushChance() { return 0.4f; }

        @Override
        public void onHit(BeastBrain brain, LivingEntity prey) {
            // while it can't be seen it circles round to another side
            AbstractLatexBeast mob = brain.mob;
            Vec3 out = new Vec3(mob.getX() - prey.getX(), 0, mob.getZ() - prey.getZ());
            if (out.lengthSqr() < 1e-4) return;
            double turn = Math.toRadians((mob.getRandom().nextBoolean() ? 1 : -1) * (100 + mob.getRandom().nextInt(60)));
            Vec3 side = new Vec3(out.x * Math.cos(turn) - out.z * Math.sin(turn), 0, out.x * Math.sin(turn) + out.z * Math.cos(turn)).normalize().scale(5);
            slipTo = Search.settle(mob, BlockPos.containing(prey.position().add(side)));
            slip = slipTo == null ? 0 : 35;
        }

        @Override
        public void pursue(BeastBrain brain, LivingEntity prey, boolean knows) {
            if (slip > 0 && slipTo != null && knows) {
                slip--;
                brain.moves.goTo(slipTo, 1.35);
                if (brain.moves.near(slipTo, 1.5)) slip = 0;
                return;
            }
            melee(brain, prey, knows, chaseSpeed());
        }
    }

    /** The tiger likes to lie in wait, and closes the last few blocks in one pounce. */
    static class Tiger extends Style {
        private int cooldown;

        @Override public float ambushChance() { return 0.6f; }
        @Override public double leapRange() { return 4; }

        @Override
        public void onSpot(BeastBrain brain, LivingEntity prey) {
            if (brain.idle().lurking()) cooldown = 0; // sprung from ambush: no waiting
        }

        @Override
        public void pursue(BeastBrain brain, LivingEntity prey, boolean knows) {
            AbstractLatexBeast mob = brain.mob;
            if (cooldown > 0) cooldown--;
            double d2 = mob.distanceToSqr(prey);
            if (knows && cooldown == 0 && brain.seesPrey() && mob.onGround() && !mob.isDucking() && !mob.isSqueezing() && !mob.isInWater()
                    && d2 > 16 && d2 < 100 && mob.getRandom().nextInt(8) == 0
                    && mob.level().noCollision(mob, mob.getBoundingBox().move(0, 1.3, 0))) {
                lunge(mob, prey, 0.16, 1.6, 0.5, 1.15f);
                cooldown = 80;
                return;
            }
            if (!mob.onGround() && cooldown > 60) { // mid-pounce: claws out on the way down
                brain.tryAttack(prey);
                return;
            }
            melee(brain, prey, knows, chaseSpeed());
        }
    }

    /** The dragon keeps its distance and spits. It backs off if you close in, and only bites when cornered. */
    static class Dragon extends Style {
        private int spit = 20, shift;
        private @Nullable Vec3 stand;
        private int misses, closing, lastHit = -1;

        @Override public double sight() { return 1.15; }
        @Override public boolean flanks() { return false; }
        @Override public float ambushChance() { return 0.15f; }

        @Override
        public void pursue(BeastBrain brain, LivingEntity prey, boolean knows) {
            AbstractLatexBeast mob = brain.mob;
            if (!knows) {
                brain.goToLastKnown(1.0);
                return;
            }
            double d = mob.distanceTo(prey);
            mob.getLookControl().setLookAt(prey, 30f, 30f);
            if (spit > 0) spit--;
            if (closing > 0) {
                // its spit keeps hitting something in the way: go in and use its teeth for a while
                if (--closing == 0) misses = 0;
                melee(brain, prey, true, 1.1);
                return;
            }
            if (!brain.seesPrey() || d > 15) {
                stand = null;
                brain.moves.goTo(prey.position(), 1.05); // get a line on it
                diveAfter(brain, prey);
                return;
            }
            if (--shift <= 0 || stand == null) {
                shift = 30 + mob.getRandom().nextInt(30);
                if (d < 6) stand = away(mob, prey, 9); // too close: fall back
                else if (d > 11) stand = prey.position();
                else {
                    // in range: keep moving so it isn't a sitting target
                    Vec3 to = new Vec3(prey.getX() - mob.getX(), 0, prey.getZ() - mob.getZ()).normalize();
                    double sign = mob.getRandom().nextBoolean() ? 1 : -1;
                    stand = Search.settle(mob, BlockPos.containing(mob.position().add(-to.z * sign * 4, 0, to.x * sign * 4)));
                }
            }
            if (stand != null && !brain.moves.near(stand, 1.2)) brain.moves.goTo(stand, d < 6 ? 1.15 : 0.9);
            if (d < 3.3) brain.tryAttack(prey);
            else if (spit == 0 && mob instanceof GooDragonEntity dragon) {
                // did the last one land?
                boolean landed = prey.getLastHurtByMob() == mob && prey.getLastHurtByMobTimestamp() != lastHit;
                lastHit = prey.getLastHurtByMobTimestamp();
                misses = landed ? 0 : misses + 1;
                if (misses > 3) {
                    closing = 200;
                    stand = null;
                    return;
                }
                dragon.performRangedAttack(prey, 1f);
                spit = 35 + mob.getRandom().nextInt(20);
            }
        }
    }

    /**
     * Bats find you by ear as much as by eye: they notice things all round them, but not far off. They don't stay
     * and fight. They swoop, bite, and are gone up out of reach before coming round again.
     */
    static class Bat extends Style {
        private int retreat, swoop;
        private @Nullable Vec3 perch;

        @Override public float halfFov() { return 180; }
        @Override public double sight() { return 0.6; }
        @Override public double hearing() { return 1.6; }
        @Override public boolean flanks() { return false; }
        @Override public float ambushChance() { return 0.5f; }
        @Override public double patrolSpeed() { return 1.0; }
        @Override public boolean usesCover(BeastBrain brain) { return false; } // nothing to hide behind up there

        @Override
        public double ambushBonus(BeastBrain brain, BlockPos pos) {
            // bats roost under a roof
            for (int up = 1; up <= 2; up++) {
                if (brain.mob.level().getBlockState(pos.above(up)).blocksMotion()) return 6;
            }
            return 0;
        }

        private void breakOff(BeastBrain brain, LivingEntity prey) {
            AbstractLatexBeast mob = brain.mob;
            perch = null;
            for (int i = 0; i < 6 && perch == null; i++) {
                double angle = mob.getRandom().nextDouble() * Math.PI * 2;
                Vec3 p = prey.position().add(Math.cos(angle) * 6, 3 + mob.getRandom().nextInt(2), Math.sin(angle) * 6);
                if (mob.level().noCollision(mob, mob.getBoundingBox().move(p.subtract(mob.position())))) perch = p;
            }
            retreat = perch == null ? 0 : 35 + mob.getRandom().nextInt(30);
            swoop = 0;
        }

        @Override public void onHit(BeastBrain brain, LivingEntity prey) { breakOff(brain, prey); }

        @Override
        public void pursue(BeastBrain brain, LivingEntity prey, boolean knows) {
            if (!knows) {
                brain.goToLastKnown(1.2);
                return;
            }
            brain.mob.getLookControl().setLookAt(prey, 30f, 30f);
            if (retreat > 0 && perch != null) {
                retreat--;
                brain.moves.goTo(perch, 1.3);
                if (brain.moves.near(perch, 1.2)) retreat = Math.min(retreat, 12);
                return;
            }
            brain.moves.goTo(prey.position().add(0, prey.getBbHeight() * 0.6, 0), 1.4);
            if (!brain.tryAttack(prey) && ++swoop > 140) breakOff(brain, prey); // can't get at it: circle and try again
        }
    }

    /**
     * The snake doesn't patrol. It picks a place people walk, melts into a puddle there and waits to be stepped
     * on. If its prey gets away it doesn't go looking: it makes a new puddle where it lost them.
     */
    static class Snake extends Style {
        @Override public float halfFov() { return 70; }
        @Override public float ambushChance() { return 1f; }
        @Override public int loseTicks() { return 120; }

        @Override
        public void startLurking(BeastBrain brain) {
            brain.mob.setStalking(false);
            if (brain.mob instanceof GooSnakeEntity snake) snake.tryHide();
        }

        @Override
        public boolean keepLurking(BeastBrain brain) {
            if (brain.mob instanceof GooSnakeEntity snake && !snake.isHidden()) snake.tryHide();
            return true;
        }

        @Override
        public boolean onLost(BeastBrain brain) {
            brain.calm();
            brain.idle().lurkHere();
            return true;
        }
    }

    /**
     * Sharks own the water, at any hour. In it they're faster than a swimmer and finish with a charge. They'll
     * come ashore after you, but they're slower there.
     */
    static class Shark extends Style {
        private int charge;

        @Override public int trackTicks() { return 60; }
        @Override public float ambushChance() { return 0.2f; }
        @Override public double patrolSpeed() { return 0.8; }

        @Override
        public void pursue(BeastBrain brain, LivingEntity prey, boolean knows) {
            AbstractLatexBeast mob = brain.mob;
            if (charge > 0) charge--;
            boolean swimming = mob.isInWater();
            double d = mob.distanceTo(prey);
            if (swimming && knows && charge == 0 && brain.seesPrey() && d > 3.5 && d < 9) {
                Vec3 dir = prey.position().add(0, prey.getBbHeight() * 0.4, 0).subtract(mob.position()).normalize();
                mob.setDeltaMovement(mob.getDeltaMovement().scale(0.3).add(dir.scale(0.95)));
                mob.hasImpulse = true;
                mob.playSound(ModSounds.voice(mob.strain()).call(), 1.1f, 0.9f);
                BeastActions.play(mob, BeastAction.LUNGE);
                charge = 70;
            }
            melee(brain, prey, knows, swimming ? 1.35 : 1.0);
        }

        @Override public double searchSpeed() { return 1.1; }
    }

    /**
     * Squids lurk deep. They come up at you from underneath, and a hit drags you down with them. On land they're
     * clumsy.
     */
    static class Squid extends Style {
        @Override public float ambushChance() { return 0.6f; }
        @Override public double sight() { return 0.85; }

        @Override
        public double ambushBonus(BeastBrain brain, BlockPos pos) {
            return brain.mob.level().getFluidState(pos.above(2)).isSource() ? 4 : 0; // deep water
        }

        @Override
        public void pursue(BeastBrain brain, LivingEntity prey, boolean knows) {
            AbstractLatexBeast mob = brain.mob;
            boolean swimming = mob.isInWater();
            if (swimming && knows && prey.isInWater() && flatDistance(mob, prey) > 2.5) {
                BlockPos under = BlockPos.containing(prey.getX(), prey.getY() - 3, prey.getZ());
                if (mob.level().getFluidState(under).isSource()) {
                    brain.moves.goTo(Vec3.atBottomCenterOf(under), 1.25);
                    mob.getLookControl().setLookAt(prey, 30f, 30f);
                    brain.tryAttack(prey);
                    return;
                }
            }
            melee(brain, prey, knows, swimming ? 1.25 : 0.95);
        }

        @Override
        public void onHit(BeastBrain brain, LivingEntity prey) {
            if (!prey.isInWater()) return;
            Vec3 v = prey.getDeltaMovement();
            prey.setDeltaMovement(v.x * 0.5, -0.45, v.z * 0.5);
            prey.hurtMarked = true;
        }
    }

    /**
     * The deer wants nothing to do with you: it keeps away, and only turns if you crowd it or hurt it. Then it
     * charges, knocks you back, bounds off and charges again.
     */
    static class Deer extends Style {
        private int bound;
        private @Nullable Vec3 boundTo;
        private int fleeing;
        private @Nullable Vec3 fleeTo;

        @Override public float halfFov() { return 150; }
        @Override public double hearing() { return 1.4; }
        @Override public boolean flanks() { return false; }
        @Override public boolean calls(BeastBrain brain) { return false; }
        @Override public boolean answersCalls(BeastBrain brain) { return false; }
        @Override public boolean investigates(BeastBrain brain) { return false; }
        @Override public float ambushChance() { return 0; }
        @Override public double chaseSpeed() { return 1.35; }
        @Override public int loseTicks() { return 80; }
        @Override public int searchTicks() { return 200; }

        @Override
        public boolean wantsPrey(BeastBrain brain, LivingEntity candidate) {
            return candidate == brain.grudge() || brain.mob.distanceToSqr(candidate) < 16;
        }

        @Override
        public boolean idle(BeastBrain brain) {
            AbstractLatexBeast mob = brain.mob;
            if (fleeing > 0 && fleeTo != null) {
                fleeing--;
                brain.moves.goTo(fleeTo, 1.4);
                if (brain.moves.near(fleeTo, 1.5)) fleeing = 0;
                return true;
            }
            LivingEntity near = brain.nearestNoticed(12, 0.5f);
            if (near instanceof Player) {
                fleeTo = away(mob, near, 14);
                fleeing = fleeTo == null ? 0 : 60;
                return fleeTo != null;
            }
            return false;
        }

        @Override
        public void onHit(BeastBrain brain, LivingEntity prey) {
            boundTo = away(brain.mob, prey, 10);
            bound = boundTo == null ? 0 : 50;
        }

        @Override
        public void pursue(BeastBrain brain, LivingEntity prey, boolean knows) {
            AbstractLatexBeast mob = brain.mob;
            if (prey != brain.grudge() && mob.distanceToSqr(prey) > 100) { // you backed off: so does it
                brain.calm();
                return;
            }
            if (bound > 0 && boundTo != null) {
                bound--;
                brain.moves.goTo(boundTo, 1.3);
                if (brain.moves.near(boundTo, 1.5)) bound = 0;
                return;
            }
            melee(brain, prey, knows, chaseSpeed());
        }
    }
}
