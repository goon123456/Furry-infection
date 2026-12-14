package com.latexoutbreak.client.anim;

import com.latexoutbreak.anim.BeastAction;
import com.latexoutbreak.client.model.AnthroBeastModel;
import com.latexoutbreak.entity.LatexBeast;
import com.latexoutbreak.infection.Strain;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

/**
 * Procedural animation layered on top of the biped animation of {@link AnthroBeastModel}, for creatures and
 * transformed players alike:
 * <ul>
 *   <li><b>Idle:</b> breathing, head tilts, sniffing and looking around (creatures), wing stretches.</li>
 *   <li><b>Movement:</b> a forward lean when running, swimming strokes, the stalker's low crouch.</li>
 *   <li><b>Combat:</b> a different attack per strain (claw slash, bite, headbutt, tentacle lash, tail whip), raised
 *       claws while hunting, ears pinned back and tail up when aggressive, a flinch when hurt, a slump when dying.</li>
 *   <li><b>Actions</b> sent by the server ({@link BeastAction}): howls, lunges, absorbing, hatching, growing up,
 *       spitting, the transformation squirm and the player emotes.</li>
 * </ul>
 * Body-level effects (squashing into a puddle, pulsing, melting on death) are in AnthroBeastRenderer.
 */
public final class BeastAnimator {
    private enum Attack { CLAW, BITE, HEADBUTT, LASH, TAIL_WHIP }

    /** Whether to pose this entity sitting: pets told to sit, or players using the sit emote. */
    public static boolean sitting(LivingEntity entity, float limbDistance) {
        if (ClientBeastActions.progress(entity, BeastAction.SIT, 0) < 0) return false;
        if (limbDistance > 0.15f || !entity.onGround() || entity.isInWater()) {
            ClientBeastActions.stop(entity); // walking off ends the sit
            return false;
        }
        return true;
    }

    /**
     * How far each creature is into its standing states, eased over a few ticks so nothing snaps when a state
     * flips: raising its claws to hunt, dropping into a stalk, starting to swim, taking off, breaking into a run.
     * Each value runs 0 to 1. Kept per entity on the client and advanced once a frame.
     */
    public static final class Mood {
        private float lastAge = Float.NaN, lastAttack;
        private float hunt, idle, swim, stalk, air, run, duck;
        /** Which arm the current claw swing uses: 1 right, -1 left. Flips with every new swing. */
        private int side = 1;

        public float hunt() { return smooth(hunt); }
        public float idle() { return smooth(idle); }
        public float swim() { return smooth(swim); }
        public float stalk() { return smooth(stalk); }
        public float air() { return smooth(air); }
        public float run() { return smooth(run); }
        private float duckDrop;
        /** How far into its duck under a low ceiling it is, 0 to 1. */
        public float duck() { return smooth(duck); }
    }

    private static final Map<LivingEntity, Mood> MOODS = new WeakHashMap<>();

    private static float ease(float value, float target, float step) {
        return value < target ? Math.min(target, value + step) : Math.max(target, value - step);
    }

    private static boolean swimming(LivingEntity entity) {
        return entity.isInWater() && !entity.onGround() && !(entity instanceof Player && entity.isVisuallySwimming());
    }

    /** How far a full stalking crouch lowers the top of the head, in model pixels (see {@link #lean}). */
    private static final float STALK_DROP = 4.2f * 1.15f;

    /**
     * How far a creature has to lower its head to get under the ceiling it's ducking beneath, in pixels of the
     * 32-pixel figure, with a little to spare for its ears. Zero when it isn't ducking.
     */
    private static float duckDrop(LivingEntity entity) {
        if (!(entity instanceof com.latexoutbreak.entity.AbstractLatexBeast beast) || !beast.isDucking()) return 0;
        float standing = entity.getType().getDimensions().height() * entity.getScale() * com.latexoutbreak.client.AnthroBeastRenderer.variety(entity)[0];
        return 32f * Math.max(0, 1 - entity.getBbHeight() / standing) + 3.5f;
    }

    /** Advances this entity's eased states to this frame and returns them. Call once per setupAnim, first. */
    public static Mood mood(AnthroBeastModel<?> m, LivingEntity entity, float limbDistance, float age) {
        Mood md = MOODS.computeIfAbsent(entity, e -> new Mood());
        boolean player = entity instanceof Player;
        boolean dead = entity.deathTime > 0;
        boolean aggressive = !player && !dead && entity instanceof Mob mob && mob.isAggressive();
        boolean swimming = swimming(entity);
        boolean airborne = !entity.onGround() && !entity.isInWater();
        boolean idle = !player && !dead && !aggressive && !swimming && limbDistance < 0.15f && ClientBeastActions.get(entity) == null;
        boolean stalking = entity instanceof LatexBeast beast && beast.isStalking();
        float run = md.run;
        if (swimming || m.riding || m.crouching || dead) run = 0;
        else if (entity.onGround()) {
            run = player ? (entity.isSprinting() ? Mth.clamp(limbDistance * 1.5f, 0, 1) : 0) : Mth.clamp((limbDistance - 0.45f) / 0.4f, 0, 1);
        } // in the air (a jump mid-run) it holds what it had

        float dt = age - md.lastAge;
        if (Float.isNaN(dt) || dt < 0 || dt > 10) dt = 1000; // first sight of this entity: no easing
        md.lastAge = age;
        md.hunt = ease(md.hunt, aggressive ? 1 : 0, dt * 0.2f);
        md.idle = ease(md.idle, idle ? 1 : 0, dt * 0.15f);
        md.swim = ease(md.swim, swimming ? 1 : 0, dt * 0.18f);
        md.stalk = ease(md.stalk, stalking ? 1 : 0, dt * 0.12f);
        md.air = ease(md.air, airborne ? 1 : 0, dt * 0.25f);
        md.run = ease(md.run, run, dt * 0.2f);
        float drop = duckDrop(entity);
        if (drop > 0) md.duckDrop = drop;
        md.duck = ease(md.duck, drop > 0 ? 1 : 0, dt * 0.15f);

        float attack = m.attackTime;
        if (attack > 0 && (md.lastAttack <= 0 || attack < md.lastAttack - 0.5f)) md.side = -md.side; // a new swing
        md.lastAttack = attack;
        return md;
    }

    public static void animate(AnthroBeastModel<?> m, LivingEntity entity, Mood md, float limbAngle, float limbDistance, float age) {
        reset(m);
        float partial = age - entity.tickCount;
        boolean player = entity instanceof Player;
        boolean dead = entity.deathTime > 0;
        ClientBeastActions.Active action = ClientBeastActions.get(entity);
        float p = action == null ? -1 : Mth.clamp((entity.level().getGameTime() - action.start() + partial) / action.action().duration(), 0, 1);
        float hurt = dead ? 0 : Math.max(0, entity.hurtTime - partial) / 10f;

        breathe(m, age);
        if (md.run() > 0) run(m, md.run());
        if (md.swim() > 0) swim(m, age, md.swim());
        if (md.air() > 0 && m.rightWing() != null) fly(m, md.air());
        float drop = md.duck() * md.duckDrop;
        float low = Math.max(md.stalk(), Math.min(1, drop / STALK_DROP));
        if (low > 0) stalk(m, age, limbDistance, low);
        if (drop > STALK_DROP) stoop(m, drop - STALK_DROP);
        if (md.idle() > 0) idleHead(m, entity, age, md.idle());
        if (md.air() < 1 && md.swim() < 1 && action == null) idleWings(m, entity, age, (1 - md.air()) * (1 - md.swim()));

        if (md.hunt() > 0) hunting(m, age, md.hunt());
        else idleJaw(m, entity, age, limbDistance);
        if (!player && !dead && m.attackTime > 0) attack(m, md.side, age);
        moodParts(m, md.hunt(), hurt, age);
        if (hurt > 0) flinch(m, hurt);

        if (dead) dying(m, (entity.deathTime + partial) / 20f);
        else if (action != null) action(m, entity, action.action(), p, age);
    }

    // ---- reset -------------------------------------------------------------------------------

    /** Clear what HumanoidModel doesn't reset itself, so nothing from last frame leaks in. */
    private static void reset(AnthroBeastModel<?> m) {
        m.head.zRot = 0;
        m.head.z = 0;
        m.head.x = 0;
        m.body.zRot = 0;
        m.body.z = 0;
        m.body.xScale = m.body.yScale = m.body.zScale = 1;
        m.hat.copyFrom(m.head);
        for (String n : new String[]{"snout"}) if (m.head.hasChild(n)) m.head.getChild(n).resetPose();
        if (m.jaw() != null) m.jaw().resetPose();
    }

    /** Opens the lower jaw (radians), never closing it past what's already set this frame. */
    private static void jaw(AnthroBeastModel<?> m, float open) {
        if (m.jaw() != null) m.jaw().xRot = Math.max(m.jaw().xRot, open);
    }

    // ---- idle --------------------------------------------------------------------------------

    private static void breathe(AnthroBeastModel<?> m, float age) {
        float s = Mth.sin(age * 0.08f) * 0.018f;
        m.body.xScale = 1 + s;
        m.body.zScale = 1 + s * 1.5f;
        m.rightArm.zRot += s * 2.5f;
        m.leftArm.zRot -= s * 2.5f;
    }

    /** Every creature has its own rhythm of tilting its head, sniffing the ground and looking around. */
    private static void idleHead(AnthroBeastModel<?> m, LivingEntity entity, float age, float w) {
        int id = entity.getId();
        float c = (age + id * 37) % 260f;
        float side = (id & 1) == 0 ? 1 : -1;
        if (c < 40) {
            m.head.zRot += Mth.sin(c / 40f * Mth.PI) * 0.32f * side * w;
        } else if (c >= 100 && c < 135) {
            float env = window(c, 100, 135, 6) * w;
            m.head.xRot += (0.45f + Mth.sin(c * 1.7f) * 0.1f) * env;
            m.head.z -= 1.0f * env;
        } else if (c >= 180 && c < 230) {
            m.head.yRot += Mth.sin((c - 180) / 50f * Mth.TWO_PI) * 0.7f * w;
        }
    }

    /** Folded wings now and then stretch out and settle again. */
    private static void idleWings(AnthroBeastModel<?> m, LivingEntity entity, float age, float w) {
        if (m.rightWing() == null) return;
        float c = (age + entity.getId() * 53) % 420f;
        if (c >= 50) return;
        float env = Mth.sin(c / 50f * Mth.PI) * w;
        m.rightWing().yRot -= 0.55f * env;
        m.leftWing().yRot += 0.55f * env;
        m.rightWing().zRot += 0.35f * env;
        m.leftWing().zRot -= 0.35f * env;
    }

    /** Ears pin back and the tail goes up when angry or hurt; both ease in and out. */
    private static void moodParts(AnthroBeastModel<?> m, float hunt, float hurt, float age) {
        float back = Math.max(0.6f * hunt, 0.9f * Math.min(1, hurt * 3));
        if (back > 0 && m.rightEar() != null) {
            m.rightEar().xRot -= back;
            m.leftEar().xRot -= back;
        }
        List<ModelPart> tail = m.tail();
        if (hunt > 0 && !tail.isEmpty() && m.strain() != Strain.SNAKE) {
            tail.get(0).xRot += 0.45f * hunt;
            tail.get(0).yRot += Mth.sin(age * 0.5f) * 0.15f * hunt;
        }
    }

    // ---- movement ----------------------------------------------------------------------------

    /** A share of vanilla's sneaking pose: body pitched forward with the head, arms and legs following. */
    private static void lean(AnthroBeastModel<?> m, float f) {
        m.body.xRot += 0.5f * f;
        m.body.y += 3.2f * f;
        m.head.y += 4.2f * f;
        m.rightArm.y += 3.2f * f;
        m.leftArm.y += 3.2f * f;
        m.rightArm.xRot += 0.4f * f;
        m.leftArm.xRot += 0.4f * f;
        m.rightLeg.z += 3.9f * f;
        m.leftLeg.z += 3.9f * f;
        m.rightLeg.y += 0.2f * f;
        m.leftLeg.y += 0.2f * f;
        m.hat.copyFrom(m.head);
    }

    /**
     * Tips the torso forward (positive) or back from the hips. The body part pivots at the neck, so the neck,
     * head and shoulders are carried along to keep the waist sitting on the legs.
     */
    private static void pitchBody(AnthroBeastModel<?> m, float angle) {
        float dy = 12 * (1 - Mth.cos(angle)), dz = -12 * Mth.sin(angle);
        m.body.xRot += angle;
        for (ModelPart part : new ModelPart[]{m.body, m.head, m.rightArm, m.leftArm}) {
            part.y += dy;
            part.z += dz;
        }
        m.hat.copyFrom(m.head);
    }

    /** Leaning into a run, arms pumping harder. */
    private static void run(AnthroBeastModel<?> m, float run) {
        lean(m, 0.45f * run);
        m.rightArm.xRot *= 1 + 0.15f * run;
        m.leftArm.xRot *= 1 + 0.15f * run;
    }

    /** Breaststroke: arms reach up and sweep out and back, legs flutter-kick, tails sweep. */
    private static void swim(AnthroBeastModel<?> m, float age, float w) {
        float t = age * 0.22f;
        float stroke = Mth.sin(t);
        float reach = -2.7f + stroke * 0.35f, out = 0.25f + Math.max(0, stroke) * 1.1f;
        m.rightArm.xRot = Mth.lerp(w, m.rightArm.xRot, reach);
        m.leftArm.xRot = Mth.lerp(w, m.leftArm.xRot, reach);
        // With the arms overhead a negative roll swings the right arm outwards, away from the head.
        m.rightArm.zRot = Mth.lerp(w, m.rightArm.zRot, -out);
        m.leftArm.zRot = Mth.lerp(w, m.leftArm.zRot, out);
        m.rightLeg.xRot = Mth.lerp(w, m.rightLeg.xRot, Mth.sin(t * 2) * 0.5f);
        m.leftLeg.xRot = Mth.lerp(w, m.leftLeg.xRot, -Mth.sin(t * 2) * 0.5f);
        List<ModelPart> tail = m.tail();
        for (int i = 0; i < tail.size(); i++) tail.get(i).yRot += Mth.sin(t * 1.5f - i * 0.7f) * 0.35f * w;
        if (!tail.isEmpty() && m.strain() != Strain.SNAKE) tail.get(0).xRot += 0.4f * w; // floats up clear of the kicking legs
    }

    /** In the air on wings: arms tucked forward and legs trailing instead of walking on nothing. */
    private static void fly(AnthroBeastModel<?> m, float w) {
        m.rightArm.xRot = Mth.lerp(w, m.rightArm.xRot, m.rightArm.xRot * 0.25f - 0.35f);
        m.leftArm.xRot = Mth.lerp(w, m.leftArm.xRot, m.leftArm.xRot * 0.25f - 0.35f);
        m.rightLeg.xRot = Mth.lerp(w, m.rightLeg.xRot, m.rightLeg.xRot * 0.3f + 0.3f);
        m.leftLeg.xRot = Mth.lerp(w, m.leftLeg.xRot, m.leftLeg.xRot * 0.3f + 0.3f);
    }

    /** Low and slow, shoulders rolling: a cat stalking prey. */
    private static void stalk(AnthroBeastModel<?> m, float age, float limbDistance, float w) {
        lean(m, 1.15f * w);
        m.head.xRot -= 0.45f * w; // eyes stay on the prey
        m.head.z -= 1.5f * w;     // and the head stays clear of the hunched shoulders
        float roll = Mth.sin(age * 0.35f) * Math.min(1, limbDistance * 3) * 0.12f;
        m.body.zRot += roll * w;
        m.rightArm.xRot = Mth.lerp(w, m.rightArm.xRot, -0.9f + Mth.sin(age * 0.35f) * 0.3f);
        m.leftArm.xRot = Mth.lerp(w, m.leftArm.xRot, -0.9f - Mth.sin(age * 0.35f) * 0.3f);
        if (!m.tail().isEmpty()) {
            m.tail().get(0).xRot += 0.5f * w;
            for (int i = 1; i < m.tail().size(); i++) m.tail().get(i).yRot += Mth.sin(age * 0.6f - i) * 0.2f * w; // tip twitches
        }
        m.hat.copyFrom(m.head);
    }

    /**
     * Lower still than a stalk, for the big ones under a low ceiling: the torso tips over from the hips until the
     * head has come down {@code pixels} more, close to going on all fours.
     */
    private static void stoop(AnthroBeastModel<?> m, float pixels) {
        float already = 0.5f * 1.15f; // how far the stalk has tipped the torso
        float angle = (float) Math.acos(Mth.clamp(Mth.cos(already) - pixels / 12f, -1, 1)) - already;
        float before = m.head.z;
        pitchBody(m, angle);
        m.head.xRot -= angle * 0.85f; // still looking ahead, not at the floor
        // keep its weight over its feet: everything slides back half as far as the head went forward
        float back = (before - m.head.z) * 0.5f;
        for (ModelPart part : new ModelPart[]{m.body, m.head, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg}) part.z += back;
        m.hat.copyFrom(m.head);
    }

    // ---- combat ------------------------------------------------------------------------------

    /** Panting after a run and the odd yawn. */
    private static void idleJaw(AnthroBeastModel<?> m, LivingEntity entity, float age, float limbDistance) {
        if (m.jaw() == null) return;
        if (limbDistance > 0.5f) jaw(m, 0.12f + Mth.sin(age * 0.9f) * 0.08f);
        float c = (age + entity.getId() * 71) % 600f;
        if (c < 30) jaw(m, Mth.sin(c / 30f * Mth.PI) * 0.75f);
    }

    /** Claws raised and reaching while it hunts. */
    private static void hunting(AnthroBeastModel<?> m, float age, float w) {
        jaw(m, (0.18f + Mth.sin(age * 0.23f) * 0.1f) * w); // a snarl
        float sway = Mth.sin(age * 0.09f) * 0.05f;
        m.rightArm.xRot = Mth.lerp(w, m.rightArm.xRot, Math.min(m.rightArm.xRot, -1.25f + sway));
        m.leftArm.xRot = Mth.lerp(w, m.leftArm.xRot, Math.min(m.leftArm.xRot, -1.25f - sway));
        m.rightArm.zRot -= 0.12f * w;
        m.leftArm.zRot += 0.12f * w;
    }

    private static Attack attackFor(Strain strain, int side) {
        return switch (strain) {
            case SHARK, SNAKE -> Attack.BITE;
            case DRAGON -> side > 0 ? Attack.BITE : Attack.TAIL_WHIP;
            case DEER -> Attack.HEADBUTT;
            case SQUID -> Attack.LASH;
            default -> Attack.CLAW;
        };
    }

    /** side: which arm claws (1 right, -1 left); it alternates from one swing to the next. */
    private static void attack(AnthroBeastModel<?> m, int side, float age) {
        float a = m.attackTime;
        float[] T = {0f, 0.35f, 0.6f, 1f};
        switch (attackFor(m.strain(), side)) {
            case CLAW -> {
                jaw(m, kf(a, T, 0.2f, 0.45f, 0.3f, 0.2f));
                float body = kf(a, T, 0, 0.25f, -0.4f, 0) * side;
                twistBody(m, body);
                ModelPart arm = side > 0 ? m.rightArm : m.leftArm;
                // Up and out to the side, then down across the front of the chest. A negative roll leans the
                // right arm away from the head while it's raised, and across the body once it points forward.
                // Each swing starts and ends on whatever pose the arm was already in, so it never snaps.
                arm.xRot = kf(a, T, arm.xRot, -2.7f, -0.9f, arm.xRot);
                arm.zRot = kf(a, T, arm.zRot, -0.35f * side, -0.65f * side, arm.zRot);
            }
            case BITE -> {
                jaw(m, kf(a, T, 0.2f, 0.9f, 0.05f, 0.2f)); // wide open, then snaps shut
                m.head.z += kf(a, T, 0, 1.5f, -3.5f, 0);
                m.head.xRot += kf(a, T, 0, -0.35f, 0.45f, 0);
                pitchBody(m, kf(a, T, 0, -0.05f, 0.25f, 0));
                m.rightArm.xRot = Math.min(m.rightArm.xRot, -1.4f);
                m.leftArm.xRot = Math.min(m.leftArm.xRot, -1.4f);
                if (m.head.hasChild("snout")) m.head.getChild("snout").z += kf(a, T, 0, 0, -0.8f, 0);
            }
            case HEADBUTT -> {
                jaw(m, kf(a, T, 0.1f, 0.35f, 0, 0.1f));
                m.head.xRot += kf(a, T, 0, -0.35f, 1.05f, 0);
                m.head.z += kf(a, T, 0, 1, -2, 0);
                pitchBody(m, kf(a, T, 0, -0.1f, 0.35f, 0));
            }
            case LASH -> {
                m.rightArm.xRot = kf(a, T, m.rightArm.xRot, -2.7f, 0.2f, m.rightArm.xRot);
                m.leftArm.xRot = kf(a, T, m.leftArm.xRot, -2.7f, 0.2f, m.leftArm.xRot);
                for (ModelPart h : m.hair()) h.xRot += kf(a, T, 0, -0.6f, 0.8f, 0);
                for (ModelPart t : m.tentacles()) t.xRot += kf(a, T, 0, 0.4f, -0.5f, 0);
            }
            case TAIL_WHIP -> {
                jaw(m, kf(a, T, 0.2f, 0.5f, 0.3f, 0.2f));
                twistBody(m, kf(a, T, 0, 0.5f, -0.9f, 0));
                m.head.yRot -= kf(a, T, 0, 0.3f, -0.4f, 0);
                List<ModelPart> tail = m.tail();
                for (int i = 0; i < tail.size(); i++) tail.get(i).yRot += kf(a, T, 0, 0.35f, -1.1f, 0) * (i == 0 ? 1 : 0.6f);
                if (m.rightWing() != null) { // wings lift out of the tail's way
                    float lift = kf(a, T, 0, 0.9f, 0.9f, 0);
                    m.rightWing().zRot += lift;
                    m.leftWing().zRot -= lift;
                }
            }
        }
    }

    /** Turns the torso, carrying the shoulders around with it like vanilla's attack swing does. */
    private static void twistBody(AnthroBeastModel<?> m, float yaw) {
        m.body.yRot = yaw;
        m.rightArm.z = Mth.sin(yaw) * 5f;
        m.rightArm.x = -Mth.cos(yaw) * 5f;
        m.leftArm.z = -Mth.sin(yaw) * 5f;
        m.leftArm.x = Mth.cos(yaw) * 5f;
        m.rightArm.yRot += yaw;
        m.leftArm.yRot += yaw;
    }

    /** Recoils from a hit: head snaps back, arms fly out. h runs 1 to 0. */
    private static void flinch(AnthroBeastModel<?> m, float h) {
        float f = h * h;
        jaw(m, 0.55f * f); // a yelp
        m.head.xRot -= 0.4f * f;
        m.head.z += 1.2f * f;
        pitchBody(m, -0.12f * f);
        m.rightArm.zRot += 0.45f * f;
        m.leftArm.zRot -= 0.45f * f;
        m.hat.copyFrom(m.head);
    }

    /** Slumping as it melts (the melt itself is a renderer squash). d runs 0 to 1. */
    private static void dying(AnthroBeastModel<?> m, float d) {
        d = Mth.clamp(d, 0, 1);
        jaw(m, 0.5f * d);
        m.head.xRot = Mth.lerp(d, m.head.xRot, 0.7f);
        m.rightArm.xRot = Mth.lerp(d, m.rightArm.xRot, 0.1f);
        m.leftArm.xRot = Mth.lerp(d, m.leftArm.xRot, 0.1f);
        m.rightArm.zRot += 0.9f * d;
        m.leftArm.zRot -= 0.9f * d;
        m.rightLeg.zRot += 0.4f * d;
        m.leftLeg.zRot -= 0.4f * d;
        m.hat.copyFrom(m.head);
    }

    // ---- actions -----------------------------------------------------------------------------

    private static void action(AnthroBeastModel<?> m, LivingEntity entity, BeastAction action, float p, float age) {
        switch (action) {
            case HOWL, EMOTE_HOWL -> {
                float env = ramp(p, 0.2f, 0.25f);
                jaw(m, (0.8f + Mth.sin(age * 0.7f) * 0.08f) * env);
                m.head.xRot = Mth.lerp(env, m.head.xRot, -1.05f) + Mth.sin(age * 2.2f) * 0.03f * env;
                m.head.yRot *= 1 - env;
                pitchBody(m, -0.12f * env);
                m.rightArm.xRot = Mth.lerp(env, m.rightArm.xRot, -0.35f);
                m.leftArm.xRot = Mth.lerp(env, m.leftArm.xRot, -0.35f);
                m.rightArm.zRot += 0.35f * env;
                m.leftArm.zRot -= 0.35f * env;
                if (m.rightEar() != null) { m.rightEar().xRot -= 0.5f * env; m.leftEar().xRot -= 0.5f * env; }
                if (!m.tail().isEmpty() && m.strain() != Strain.SNAKE) m.tail().get(0).xRot += 0.5f * env;
            }
            case LUNGE -> {
                float env = ramp(p, 0.15f, 0.4f);
                jaw(m, 0.7f * env);
                lean(m, 0.9f * env);
                m.rightArm.xRot = Mth.lerp(env, m.rightArm.xRot, -2.1f);
                m.leftArm.xRot = Mth.lerp(env, m.leftArm.xRot, -2.1f);
                m.rightArm.zRot -= 0.25f * env;
                m.leftArm.zRot += 0.25f * env;
                m.rightLeg.xRot = Mth.lerp(env, m.rightLeg.xRot, 0.75f);
                m.leftLeg.xRot = Mth.lerp(env, m.leftLeg.xRot, 0.55f);
                m.head.xRot -= 0.5f * env;
                if (!m.tail().isEmpty() && m.strain() != Strain.SNAKE) m.tail().get(0).xRot += 0.6f * env; // streams out behind
            }
            case MELT -> {
                m.rightArm.zRot += 1.0f * p;
                m.leftArm.zRot -= 1.0f * p;
                m.head.xRot += 0.6f * p;
            }
            case SPRING -> {
                float env = 1 - p;
                m.rightArm.xRot = Mth.lerp(env, m.rightArm.xRot, -2.6f);
                m.leftArm.xRot = Mth.lerp(env, m.leftArm.xRot, -2.6f);
                m.rightArm.zRot -= 0.5f * env; // arms overhead: this throws them outwards
                m.leftArm.zRot += 0.5f * env;
                m.head.xRot -= 0.5f * env;
            }
            case ABSORB -> {
                float env = ramp(p, 0.2f, 0.3f);
                jaw(m, 0.6f * env);
                m.rightArm.xRot = Mth.lerp(env, m.rightArm.xRot, -0.45f);
                m.leftArm.xRot = Mth.lerp(env, m.leftArm.xRot, -0.45f);
                m.rightArm.zRot += 1.3f * env;
                m.leftArm.zRot -= 1.3f * env;
                m.head.xRot = Mth.lerp(env, m.head.xRot, -0.65f);
                pitchBody(m, -0.15f * env);
            }
            case HATCH -> {
                float curl = 1 - smooth(p);
                lean(m, 1.3f * curl);
                m.rightArm.xRot = Mth.lerp(curl, m.rightArm.xRot, -1.7f);
                m.leftArm.xRot = Mth.lerp(curl, m.leftArm.xRot, -1.7f);
                m.rightArm.zRot -= 0.55f * curl;
                m.leftArm.zRot += 0.55f * curl;
                m.head.xRot += 0.8f * curl;
            }
            case GROW -> {
                float shudder = p < 0.6f ? Mth.sin(p / 0.6f * Mth.PI) : 0;
                m.body.zRot += Mth.sin(age * 2.6f) * 0.09f * shudder;
                m.head.zRot += Mth.sin(age * 2.2f + 1) * 0.12f * shudder;
                float stretch = p >= 0.6f ? Mth.sin((p - 0.6f) / 0.4f * Mth.PI) : 0;
                m.rightArm.xRot = Mth.lerp(stretch, m.rightArm.xRot, -2.9f);
                m.leftArm.xRot = Mth.lerp(stretch, m.leftArm.xRot, -2.9f);
                m.head.xRot -= 0.5f * stretch;
            }
            case SPIT -> {
                float[] T = {0f, 0.25f, 0.45f, 1f};
                jaw(m, kf(p, T, 0, 0.4f, 0.85f, 0));
                m.head.xRot += kf(p, T, 0, -0.75f, 0.45f, 0);
                m.head.z += kf(p, T, 0, 1.2f, -2.2f, 0);
                pitchBody(m, kf(p, T, 0, -0.15f, 0.12f, 0));
            }
            case TRANSFORM -> {
                // Writhing as the goo spreads; settles at the end.
                float env = ramp(p, 0.05f, 0.15f);
                jaw(m, (0.3f + Mth.sin(age * 0.6f) * 0.25f) * env);
                m.rightArm.zRot += (0.3f + Mth.sin(age * 1.7f) * 0.3f) * env; // flailing outwards, never into the body
                m.leftArm.zRot -= (0.3f + Mth.sin(age * 1.9f + 1) * 0.3f) * env;
                m.rightArm.xRot += Mth.sin(age * 1.3f) * 0.35f * env;
                m.leftArm.xRot += Mth.sin(age * 1.1f + 2) * 0.35f * env;
                m.head.zRot += Mth.sin(age * 1.05f) * 0.22f * env;
                m.head.xRot += Mth.sin(age * 0.8f) * 0.2f * env;
                m.body.zRot += Mth.sin(age * 0.9f) * 0.06f * env;
            }
            case SIT -> {
                m.rightArm.xRot = -0.55f;
                m.leftArm.xRot = -0.55f;
                m.rightArm.zRot += 0.1f;
                m.leftArm.zRot -= 0.1f;
            }
            case STRETCH -> {
                float env = ramp(p, 0.3f, 0.3f);
                jaw(m, 0.8f * env); // a big yawn
                m.rightArm.xRot = Mth.lerp(env, m.rightArm.xRot, -3.0f);
                m.leftArm.xRot = Mth.lerp(env, m.leftArm.xRot, -3.0f);
                m.rightArm.zRot -= 0.15f * env;
                m.leftArm.zRot += 0.15f * env;
                pitchBody(m, -0.15f * env);
                m.head.xRot = Mth.lerp(env, m.head.xRot, -0.45f);
                if (!m.tail().isEmpty() && m.strain() != Strain.SNAKE) m.tail().get(0).xRot += 0.6f * env;
                if (m.rightWing() != null) { m.rightWing().yRot -= 0.6f * env; m.leftWing().yRot += 0.6f * env; }
            }
            case WAG -> {
                float env = ramp(p, 0.1f, 0.2f);
                List<ModelPart> tail = m.tail();
                if (!tail.isEmpty()) {
                    tail.get(0).yRot += Mth.sin(age * 1.3f) * 0.8f * env;
                    tail.get(0).xRot += 0.4f * env;
                    for (int i = 1; i < tail.size(); i++) tail.get(i).yRot += Mth.sin(age * 1.3f - i * 0.6f) * 0.3f * env;
                }
                if (m.rightWing() != null) { // wings half open, clear of the tail
                    m.rightWing().zRot += 0.7f * env;
                    m.leftWing().zRot -= 0.7f * env;
                }
                m.body.zRot += Mth.sin(age * 0.65f) * 0.05f * env;
                m.head.zRot += Mth.sin(age * 0.65f + 1) * 0.15f * env;
            }
            case SNIFF -> {
                float env = ramp(p, 0.15f, 0.2f);
                jaw(m, Math.max(0, Mth.sin(age * 1.8f)) * 0.08f * env);
                lean(m, 0.6f * env);
                m.head.xRot = Mth.lerp(env, m.head.xRot, 0.5f + Mth.sin(age * 1.8f) * 0.12f);
                m.head.yRot += Mth.sin(age * 0.25f) * 0.4f * env;
            }
            case SHAKE -> {
                float amp = (1 - p) * Math.min(1, p * 8);
                float w = Mth.sin(age * 3.1f);
                m.body.zRot += w * 0.22f * amp;
                m.head.zRot += Mth.sin(age * 3.1f + 0.6f) * 0.45f * amp;
                m.rightArm.zRot += (0.5f + w * 0.3f) * amp;
                m.leftArm.zRot -= (0.5f - w * 0.3f) * amp;
                if (m.rightEar() != null) { m.rightEar().zRot += w * 0.5f * amp; m.leftEar().zRot += w * 0.5f * amp; }
                for (ModelPart t : m.tail()) t.yRot += w * 0.4f * amp;
            }
        }
        m.hat.copyFrom(m.head);
    }

    // ---- curves ------------------------------------------------------------------------------

    private static float smooth(float t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** 0 to 1 over the first {@code in} of the action, 1 to 0 over the last {@code out}. */
    private static float ramp(float p, float in, float out) {
        return smooth(Math.min(p / in, (1 - p) / out));
    }

    /** 0 to 1 to 0 over [start, end], with {@code edge}-tick fades. */
    private static float window(float c, float start, float end, float edge) {
        return smooth(Math.min((c - start) / edge, (end - c) / edge));
    }

    /** Smoothly interpolated keyframes: values[i] at times[i]. */
    private static float kf(float t, float[] times, float... values) {
        if (t <= times[0]) return values[0];
        for (int i = 1; i < times.length; i++) {
            if (t <= times[i]) {
                float u = smooth((t - times[i - 1]) / (times[i] - times[i - 1]));
                return Mth.lerp(u, values[i - 1], values[i]);
            }
        }
        return values[values.length - 1];
    }

    private BeastAnimator() { }
}
