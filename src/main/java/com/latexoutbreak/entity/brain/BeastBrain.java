package com.latexoutbreak.entity.brain;

import com.latexoutbreak.GunCompat;
import com.latexoutbreak.ModSounds;
import com.latexoutbreak.entity.AbstractLatexBeast;
import com.latexoutbreak.entity.LatexBeast;
import com.latexoutbreak.entity.ai.PryDoorGoal;
import com.latexoutbreak.entity.ai.SabotageGoal;
import com.latexoutbreak.lab.Capture;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The mind of a goo creature. It replaces Minecraft's goal lists with one small state machine:
 * <ul>
 *   <li><b>Idle</b>: patrolling a route, lying in wait somewhere dark, or guarding its nest.</li>
 *   <li><b>Investigate</b>: it heard something, or was called, and has gone to look.</li>
 *   <li><b>Chase</b>: it has seen prey and is committed. Out of sight it still knows where you are for a moment;
 *       after that it heads for where it last saw you.</li>
 *   <li><b>Search</b>: it has lost you. It checks where you vanished and the hiding places around it, and only
 *       after a while gives up.</li>
 * </ul>
 * It becomes aware of things gradually (see {@link Senses}), hears noise (see {@link com.latexoutbreak.Noise}),
 * calls others and takes a place in the hunt (see {@link Pack}). How it actually fights is its {@link Style}.
 */
public final class BeastBrain {
    public enum State { IDLE, INVESTIGATE, CHASE, SEARCH }

    public final AbstractLatexBeast mob;
    public final Style style;
    public final Moves moves;
    final Idle idle;
    private final Search search;
    private final Cover cover;

    private State state = State.IDLE;
    private int stateTicks;

    /** How sure it is of each thing it can perceive, 0 to 1. At 1 it has seen you. */
    private final Map<LivingEntity, Float> awareness = new IdentityHashMap<>();
    private List<LivingEntity> candidates = List.of();
    private int candidateTimer;
    private @Nullable LivingEntity suspect;

    private @Nullable LivingEntity prey;
    private @Nullable LivingEntity told; // what the mob's target was after we last looked
    private @Nullable LivingEntity grudge;
    /** The grudge is against one of its own kind who turned on it (as opposed to prey that fought back). */
    private boolean grudgeAgainstKin;
    private Vec3 lastKnown = Vec3.ZERO, heading = Vec3.ZERO;
    private @Nullable Vec3 preyWas;
    private boolean seesPrey;
    private int unseen;
    private int attackCooldown;

    Pack.Role role = Pack.Role.DIRECT;
    private int roleTimer;
    @Nullable Vec3 packFrom; // from the prey towards whoever leads the hunt
    int callCooldown;
    private int cueCooldown;

    private @Nullable Vec3 interest;
    private boolean urgent;
    private float interestLoudness;
    private int looking;

    private final Goal pry;
    private final Goal sabotage;
    private @Nullable Goal task;

    public BeastBrain(AbstractLatexBeast mob, Style style) {
        this.mob = mob;
        this.style = style;
        this.moves = new Moves(mob);
        this.idle = new Idle(this);
        this.search = new Search(this);
        this.cover = new Cover(this);
        this.pry = new PryDoorGoal(mob);
        this.sabotage = new SabotageGoal(mob);
        moves.setMaxGap(style.leapRange());
    }

    // ---- what the rest of the mod may ask -----------------------------------------------------

    public State state() { return state; }
    public @Nullable LivingEntity prey() { return prey; }
    public boolean seesPrey() { return seesPrey; }
    public Vec3 lastKnown() { return lastKnown; }
    /** Which way the prey was moving when last seen, in blocks per tick. */
    public Vec3 heading() { return heading; }
    public int unseen() { return unseen; }
    public int stateTicks() { return stateTicks; }
    public Idle idle() { return idle; }
    /** Waiting behind something for the shooting to stop. */
    public boolean inCover() { return cover.hiding(); }
    /** Running for somewhere it can't be shot at. */
    public boolean seekingCover() { return cover.running(); }
    /** Whoever last hurt it. It'll go for them whatever they are. */
    public @Nullable LivingEntity grudge() { return grudge; }

    /** The nearest thing within {@code range} that it's at least this aware of. */
    public @Nullable LivingEntity nearestNoticed(double range, float atLeast) {
        LivingEntity best = null;
        double bestDist = range * range;
        for (Map.Entry<LivingEntity, Float> e : awareness.entrySet()) {
            if (e.getValue() < atLeast || !valid(e.getKey())) continue;
            double d = mob.distanceToSqr(e.getKey());
            if (d < bestDist) {
                bestDist = d;
                best = e.getKey();
            }
        }
        return best;
    }

    /** Where it's trying to get to right now, if anywhere (vent squeezing asks). */
    public @Nullable Vec3 goal() {
        return moves.dest();
    }

    /** How aware it is of this entity, 0 to 1. */
    public float awarenessOf(LivingEntity entity) {
        return awareness.getOrDefault(entity, 0f);
    }

    /** Is this something it would hunt at all? */
    public boolean isPrey(LivingEntity target) {
        if (target == grudge) return true;
        if (target instanceof Player) return LatexBeast.isEnemy(mob, target);
        if (target instanceof AbstractVillager || target instanceof IronGolem) return true;
        return target instanceof Mob && target instanceof LatexBeast other && LatexBeast.rivals(mob.strain(), other.strain());
    }

    /** Hunted as prey, and now one of its own kind: the hunt is over, and whatever they did while human is forgotten. */
    private boolean turnedKin(LivingEntity target) {
        return target instanceof Player && !LatexBeast.isEnemy(mob, target) && !(target == grudge && grudgeAgainstKin);
    }

    private boolean valid(@Nullable LivingEntity target) {
        return target != null && target != mob && target.isAlive() && !target.isRemoved() && target.level() == mob.level()
                && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(target) && mob.canAttack(target)
                && !(target instanceof LatexBeast beast && beast.isDisguised());
    }

    // ---- every tick ---------------------------------------------------------------------------

    public void tick() {
        if (!(mob.level() instanceof ServerLevel)) return;
        if (Capture.isRestrained(mob) || mob.isPassenger()) {
            if (state != State.IDLE) calm();
            return;
        }
        syncTarget();
        // a player who finishes transforming into this creature's own strain is one of the pack from that moment
        if (grudge != null && turnedKin(grudge)) grudge = null;
        if (prey != null && turnedKin(prey)) calm();
        stateTicks++;
        if (attackCooldown > 0) attackCooldown--;
        if (callCooldown > 0) callCooldown--;
        if (cueCooldown > 0) cueCooldown--;
        if ((mob.tickCount + mob.getId()) % 2 == 0) sense();

        switch (state) {
            case IDLE -> tickIdle();
            case INVESTIGATE -> tickInvestigate();
            case CHASE -> tickChase();
            case SEARCH -> tickSearch();
        }
        moves.tick();
        mob.setAggressive(state == State.CHASE || state == State.SEARCH);
    }

    /** Other code talks to creatures through their vanilla target: commands, the alpha's howl, tranquillisers. */
    private void syncTarget() {
        LivingEntity target = mob.getTarget();
        if (target == told) return;
        if (target == null) {
            if (state == State.CHASE) calm(); // called off
        } else if (valid(target)) {
            adopt(target);
        }
        told = mob.getTarget();
    }

    private void setTarget(@Nullable LivingEntity target) {
        if (mob.getTarget() != target) mob.setTarget(target);
        told = mob.getTarget();
    }

    private void enter(State next) {
        if (state == State.IDLE && next != State.IDLE) idle.interrupt();
        stopTask();
        mob.setStalking(false);
        state = next;
        stateTicks = 0;
        looking = 0;
        if (next != State.CHASE) {
            setTarget(null);
            seesPrey = false;
            cover.reset();
        }
    }

    /** Drops everything and goes back to what it was doing. */
    public void calm() {
        prey = null;
        interest = null;
        suspect = null;
        moves.stop();
        enter(State.IDLE);
    }

    // ---- noticing things ----------------------------------------------------------------------

    private void refreshCandidates() {
        double range = mob.getAttributeValue(Attributes.FOLLOW_RANGE) * style.sight();
        List<LivingEntity> found = mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(range, range * 0.6, range),
                e -> valid(e) && isPrey(e));
        if (prey != null && !found.contains(prey) && valid(prey)) found = append(found, prey);
        candidates = found;
        List<LivingEntity> near = found;
        awareness.keySet().removeIf(e -> !valid(e) || !near.contains(e)); // gone, or wandered off: forgotten
    }

    private static List<LivingEntity> append(List<LivingEntity> list, LivingEntity extra) {
        List<LivingEntity> copy = new ArrayList<>(list);
        copy.add(extra);
        return copy;
    }

    private static double priority(LivingEntity e) {
        if (e instanceof Player) return 1.0;
        if (e instanceof AbstractVillager) return 1.25;
        if (e instanceof IronGolem) return 2.5;
        return 1.6;
    }

    private void sense() {
        if (--candidateTimer <= 0) {
            candidateTimer = 5; // every ten ticks
            refreshCandidates();
        }
        boolean alert = state != State.IDLE;
        float halfFov = style.halfFov();
        double sight = style.sight() * (idle.guarding() ? 1.25 : 1) * (idle.lurking() ? 1.15 : 1);
        LivingEntity best = null, wary = null;
        double bestScore = Double.MAX_VALUE;
        float waryLevel = 0.3f;
        boolean preySeen = false;
        for (LivingEntity c : candidates) {
            if (!valid(c)) continue;
            float gain = Senses.notice(mob, c, halfFov, sight, alert || c == prey) * 2;
            float known = awareness.getOrDefault(c, 0f);
            known = gain > 0 ? Math.min(1, known + gain) : Math.max(0, known - 0.012f);
            if (known <= 0) awareness.remove(c);
            else awareness.put(c, known);
            if (c == prey && gain > 0) preySeen = true;
            if (known >= 1 && gain > 0 && style.wantsPrey(this, c)) {
                double score = mob.distanceToSqr(c) * priority(c) * priority(c);
                if (c == prey) score *= 0.4; // stay on what it's already after
                if (score < bestScore) {
                    bestScore = score;
                    best = c;
                }
            } else if (gain > 0 && known > waryLevel) {
                waryLevel = known;
                wary = c;
            }
        }
        seesPrey = state == State.CHASE && preySeen;
        if (wary != null && suspect == null && state == State.IDLE && cueCooldown <= 0) {
            // a low "what was that?": fair warning that it's looking your way
            mob.playSound(ModSounds.voice(mob.strain()).ambient(), 0.8f, 1.25f);
            cueCooldown = 100;
        }
        suspect = wary;
        if (best != null && (state != State.CHASE || (best != prey && !seesPrey))) spot(best);
    }

    /** It's sure: that's prey, and it's after it. */
    public void spot(LivingEntity target) {
        boolean fresh = state != State.CHASE || prey != target;
        prey = target;
        awareness.put(target, 1f);
        lastKnown = target.position();
        preyWas = null;
        heading = Vec3.ZERO;
        unseen = 0;
        seesPrey = true;
        if (state != State.CHASE) enter(State.CHASE);
        setTarget(target);
        roleTimer = 0;
        if (fresh) {
            style.onSpot(this, target);
            Pack.call(this, target);
        }
    }

    /** Told about prey by someone else: it knows where to go, but nobody needs calling. */
    public void adopt(LivingEntity target) {
        if (!valid(target)) return;
        if (state == State.CHASE && prey == target) {
            // reminded: whoever told us can see it
            lastKnown = target.position();
            unseen = Math.min(unseen, style.trackTicks());
            return;
        }
        prey = target;
        awareness.put(target, Math.max(0.6f, awarenessOf(target)));
        lastKnown = target.position();
        preyWas = null;
        heading = Vec3.ZERO;
        unseen = 0;
        if (state != State.CHASE) enter(State.CHASE);
        setTarget(target);
        roleTimer = 0;
    }

    /** A sound reached it. {@code source} is who made it, if that could be told. */
    public void hear(Vec3 pos, @Nullable LivingEntity source, double radius) {
        if (!mob.isAlive() || mob.isNoAi() || mob.isDisguised() || source == mob) return;
        double reach = radius * style.hearing();
        double dist = Math.sqrt(mob.distanceToSqr(pos));
        if (dist > reach) return;
        if (source != null && (!valid(source) || !isPrey(source))) return;
        float loud = (float) (1 - dist / reach);

        if (state == State.CHASE) {
            // out of sight but not out of earshot
            if (source == prey && !seesPrey) {
                lastKnown = pos;
                unseen = Math.min(unseen, style.trackTicks() + 20);
            }
            return;
        }
        // right beside it: it turns to see what that was
        if (source != null && dist < Math.max(3.5, reach * 0.3)) {
            awareness.merge(source, 0.35f, (a, b) -> Math.min(0.95f, a + b));
            moves.face(source.getEyePosition());
        }
        if (state == State.SEARCH) {
            if (source == null || source == prey) search.redirect(pos);
            return;
        }
        if (!style.investigates(this)) return;
        if (state == State.INVESTIGATE && interest != null && interestLoudness > loud + 0.15f && stateTicks < 100) return;
        double blur = dist * 0.12;
        Vec3 guess = pos.add((mob.getRandom().nextDouble() - 0.5) * blur, 0, (mob.getRandom().nextDouble() - 0.5) * blur);
        investigate(guess, radius >= 16 || loud > 0.55f, loud);
    }

    /** Go and look at a place. */
    public void investigate(Vec3 where, boolean urgent, float loudness) {
        if (state == State.CHASE) return;
        if (state == State.SEARCH) {
            search.redirect(where);
            return;
        }
        boolean moved = interest == null || interest.distanceToSqr(where) > 4;
        interest = where;
        this.urgent = urgent || this.urgent && state == State.INVESTIGATE;
        interestLoudness = loudness;
        if (state != State.INVESTIGATE) enter(State.INVESTIGATE);
        else if (moved) {
            stateTicks = 0;
            looking = 0;
        }
    }

    public void onHurt(DamageSource source) {
        if (!(source.getEntity() instanceof LivingEntity attacker) || attacker == mob) return;
        if (attacker instanceof LatexBeast other && !LatexBeast.rivals(mob.strain(), other.strain())) return; // an accident
        if (!valid(attacker)) return;
        grudge = attacker;
        grudgeAgainstKin = attacker instanceof Player && !LatexBeast.isEnemy(mob, attacker);
        style.onHurt(this, attacker);
        if (mob.distanceToSqr(attacker) < 18 * 18 || mob.getSensing().hasLineOfSight(attacker)) {
            if (state != State.CHASE || prey == attacker || !seesPrey || mob.distanceToSqr(attacker) < mob.distanceToSqr(prey)) spot(attacker);
        } else {
            investigate(attacker.position(), true, 1f);
        }
        Pack.alarm(this, attacker);
        if (source.getDirectEntity() instanceof AbstractArrow || GunCompat.isBullet(source)) { // arrows, bolts, tridents, bullets
            cover.shotAt(attacker, true);
            Pack.underFire(this, attacker);
        }
    }

    /** A shot from {@code shooter} passed close by, or dropped one of the pack beside it. */
    public void shotAt(LivingEntity shooter) {
        if (state == State.CHASE && shooter == prey) cover.shotAt(shooter, false);
    }

    /** Behind cover it can't see its prey, but it's listening: it doesn't lose track of where they are. */
    void keepTrack() {
        unseen = Math.min(unseen, style.trackTicks() - 1);
    }

    // ---- idle ---------------------------------------------------------------------------------

    private void tickIdle() {
        if (suspect != null && valid(suspect) && awarenessOf(suspect) < 1) {
            // something's there... it stops and stares until it's sure, or loses interest
            moves.stop();
            moves.face(suspect.getEyePosition());
            return;
        }
        if (runTask(sabotage)) return;
        if (!style.idle(this)) idle.tick();
    }

    // ---- investigating ------------------------------------------------------------------------

    private void tickInvestigate() {
        if (interest == null || stateTicks > 500) {
            calm();
            return;
        }
        if (suspect != null && valid(suspect)) moves.face(suspect.getEyePosition());
        if (looking > 0) {
            lookAround(looking);
            if (--looking == 0) calm();
            return;
        }
        boolean found = moves.goTo(interest, urgent ? style.chaseSpeed() : 0.85);
        boolean there = moves.near(interest, 2.2);
        boolean stuck = !found || (stateTicks > 20 && moves.arrived() && !moves.reachable());
        if (there || stuck) {
            moves.stop();
            moves.face(interest.add(0, 1.2, 0));
            looking = 60 + mob.getRandom().nextInt(40);
        }
    }

    /** Stands and sweeps its gaze around. */
    void lookAround(int tick) {
        if (tick % 14 != 0) return;
        float yaw = mob.yBodyRot + (mob.getRandom().nextBoolean() ? 1 : -1) * (50 + mob.getRandom().nextInt(70));
        Vec3 dir = Vec3.directionFromRotation(0, yaw);
        mob.getLookControl().setLookAt(mob.getX() + dir.x * 6, mob.getEyeY(), mob.getZ() + dir.z * 6, 25f, 25f);
        mob.setYBodyRot(Mth.rotLerp(0.5f, mob.yBodyRot, yaw));
    }

    // ---- the chase ----------------------------------------------------------------------------

    private void tickChase() {
        if (!valid(prey)) {
            calm();
            return;
        }
        if (seesPrey) {
            Vec3 now = prey.position();
            if (preyWas != null) heading = heading.scale(0.8).add(now.subtract(preyWas).scale(0.2));
            preyWas = now;
            lastKnown = now;
            unseen = 0;
        } else {
            unseen++;
            preyWas = null;
            if (unseen <= style.trackTicks()) lastKnown = prey.position(); // it can still hear you round the corner
        }
        boolean knows = seesPrey || unseen <= style.trackTicks();
        if (!knows && unseen > style.loseTicks()) {
            lose();
            return;
        }
        if (--roleTimer <= 0) {
            roleTimer = 30;
            role = Pack.role(this, prey);
        }
        if (runTask(pry)) return;
        if (!moves.busy() && !cover.tick(prey, knows)) style.pursue(this, prey, knows);
    }

    /** Lost it. Most creatures start looking; some have other ideas. */
    void lose() {
        awareness.put(prey, 0.3f);
        if (!style.onLost(this)) startSearch();
    }

    public void startSearch() {
        enter(State.SEARCH);
        search.begin(lastKnown, heading, style.searchTicks());
    }

    /**
     * The usual way to close on prey you can't see: run to where it was last seen, a little past it in the
     * direction it was going. Arriving there without finding it starts the search early.
     */
    public void goToLastKnown(double speed) {
        Vec3 flat = new Vec3(heading.x, 0, heading.z);
        Vec3 point = flat.lengthSqr() > 0.0025 ? lastKnown.add(flat.normalize().scale(2.5)) : lastKnown;
        boolean found = moves.goTo(point, speed);
        if (moves.near(lastKnown, 2.0) || moves.near(point, 1.5) || !found || (moves.arrived() && unseen > style.trackTicks() + 30)) lose();
    }

    /** Where this creature should be heading to get at its prey, allowing for its place in the hunt. */
    public Vec3 approach(LivingEntity target) {
        if (role == Pack.Role.DIRECT || mob.distanceToSqr(target) < 4.5 * 4.5) return cover.weave(target, target.position());
        Vec3 post = Pack.post(this, target, role);
        if (post == null || moves.near(post, 1.6)) {
            role = Pack.Role.DIRECT; // in place: close in
            return target.position();
        }
        return cover.weave(target, post);
    }

    /** Bites, claws or butts the prey if it's in reach. Returns true on a hit. */
    public boolean tryAttack(LivingEntity target) {
        if (attackCooldown > 0 || !mob.isWithinMeleeAttackRange(target) || !mob.getSensing().hasLineOfSight(target)) return false;
        attackCooldown = 20;
        mob.swing(InteractionHand.MAIN_HAND);
        boolean hit = mob.doHurtTarget(target);
        if (hit) style.onHit(this, target);
        return hit;
    }

    // ---- searching ----------------------------------------------------------------------------

    private void tickSearch() {
        if (prey != null && !valid(prey)) prey = null;
        if (suspect != null && valid(suspect)) moves.face(suspect.getEyePosition());
        if (!search.tick()) {
            // nothing. It gives up, with a grumble.
            mob.playSound(ModSounds.voice(mob.strain()).ambient(), 1f, 0.8f);
            calm();
        }
    }

    // ---- borrowed chores (prying doors, wrecking generators) ----------------------------------

    private boolean runTask(Goal goal) {
        if (task == goal) {
            if (goal.canContinueToUse()) {
                goal.tick();
                return true;
            }
            stopTask();
            return false;
        }
        if (task == null && goal.canUse()) {
            task = goal;
            goal.start();
            return true;
        }
        return false;
    }

    private void stopTask() {
        if (task != null) task.stop();
        task = null;
    }
}
