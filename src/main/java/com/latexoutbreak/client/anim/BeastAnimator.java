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
 * <p>
 * Nothing a creature does starts or stops dead. Every change of state runs through a {@link Spring}, so poses flow
 * into one another; its body leans into its own acceleration and banks into turns while its head stays level and
 * fixed on what it's looking at; tails, ears and wings trail after the body and settle late; its legs fold and
 * roll through each stride instead of swinging like sticks; and an attack is a slow coil, a strike, and a long
 * follow-through. The aim is motion that's a little too smooth to be comfortable.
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
     * A damped spring: a value that chases a target and never jumps. {@code zeta} 1 arrives without overshooting
     * (bodies, heads); below 1 it swings past and settles (tails, ears). Time is in ticks.
     */
    public static final class Spring {
        float x, v;

        void step(float target, float dt, float omega, float zeta) {
            if (dt <= 0) return;
            if (dt > 10) {
                x = target;
                v = 0;
                return;
            }
            int n = Math.max(1, Mth.ceil(dt * omega / 0.3f));
            float h = dt / n;
            for (int i = 0; i < n; i++) {
                v += (omega * omega * (target - x) - 2 * zeta * omega * v) * h;
                x += v * h;
            }
        }

        void set(float value) {
            x = value;
            v = 0;
        }
    }

    /** How long a strike plays for, in ticks: the hit, the follow-through, and settling back. */
    private static final float STRIKE_PEAK = 2.5f, STRIKE_FOLLOW = 8, STRIKE_END = 17;

    /**
     * Everything the animation remembers about one creature from frame to frame: how far it is into its standing
     * states (hunting, stalking, swimming, flying, running...), how it's moving, where it is in its stride, and the
     * springs that carry its body and its loose parts. Kept per entity on the client and advanced once a frame.
     */
    public static final class Mood {
        private float lastAge = Float.NaN, lastAttack, dt;
        private final Spring hunt = new Spring(), idle = new Spring(), swim = new Spring(), stalk = new Spring(),
                air = new Spring(), run = new Spring(), duck = new Spring(), gait = new Spring(), calm = new Spring();
        /** Which arm the current claw swing uses: 1 right, -1 left. Flips with every new swing. */
        private int side = 1;

        // how it's moving, measured from where it was last frame
        private double px, py, pz;
        private float yaw, vF, vR, vY, speed, yawRate, vSlow;
        /** Where it is in its stride, in radians: the right leg is furthest forward at a quarter turn. */
        private float stride;
        private final Spring lean = new Spring(), bank = new Spring(), headYaw = new Spring(), headPitch = new Spring(),
                stream = new Spring(), tailLift = new Spring(), ears = new Spring(), coil = new Spring(), recoil = new Spring();
        private final Spring[] tailYaw = {new Spring(), new Spring(), new Spring(), new Spring(), new Spring(), new Spring()};

        // attacks
        private float swingStart = -1000, strikeS = -1, strikeW, twist;
        private boolean striking;
        private final float[] armNow = new float[4], armStart = new float[4];
        private final float[] chNow = new float[11], chFrom = new float[11], chAcc = new float[11];
        private final boolean[] chUsed = new boolean[11];
        private int rangeTick = -100;
        private float range = 99;

        public float hunt() { return unit(hunt.x); }
        public float idle() { return unit(idle.x); }
        public float swim() { return unit(swim.x); }
        public float stalk() { return unit(stalk.x); }
        public float air() { return unit(air.x); }
        public float run() { return unit(run.x); }
        private float duckDrop;
        /** How far into its duck under a low ceiling it is, 0 to 1. */
        public float duck() { return unit(duck.x); }
        /** How much it's walking, 0 standing to 1 in full stride. */
        public float gait() { return unit(gait.x); }
        /** How far forward it's leaning into its own acceleration (negative: rocking back as it stops), radians. */
        public float lean() { return lean.x; }
        /** How far it's banking into a turn, radians. Positive tips its head to its left. */
        public float bank() { return bank.x; }
        /** How hard the air is pulling its tail out behind it, 0 to 1 or a little over as it swings past. */
        public float stream() { return stream.x; }
        /** The tail floating up as it falls, radians. */
        public float tailLift() { return tailLift.x; }
        /** How far tail segment {@code i} is trailing off to one side, radians. */
        public float tailYaw(int i) { return tailYaw[Math.min(i, tailYaw.length - 1)].x; }
        /** Ears blown back, radians. */
        public float ears() { return ears.x; }
    }

    private static final Map<LivingEntity, Mood> MOODS = new WeakHashMap<>();

    /** This entity's state as of the last frame it was drawn, or null if it never has been. */
    public static Mood peek(LivingEntity entity) {
        return MOODS.get(entity);
    }

    private static float unit(float v) {
        return v < 0.0015f ? 0 : v > 0.9985f ? 1 : v;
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

    /** How far away the nearest thing it might be about to hit is: what makes it coil. Looked up every other tick. */
    private static float range(Mood md, LivingEntity entity) {
        if (entity.tickCount - md.rangeTick < 2 && entity.tickCount >= md.rangeTick) return md.range;
        md.rangeTick = entity.tickCount;
        double best = 99 * 99;
        for (LivingEntity other : entity.level().getEntitiesOfClass(LivingEntity.class, entity.getBoundingBox().inflate(5),
                e -> e != entity && e.isAlive() && !(e instanceof LatexBeast) && !e.isSpectator()
                        && (e instanceof Player || e instanceof net.minecraft.world.entity.npc.AbstractVillager
                        || e instanceof net.minecraft.world.entity.animal.IronGolem))) {
            if (other instanceof Player p) {
                com.latexoutbreak.client.ClientInfectionState.Entry state = com.latexoutbreak.client.ClientInfectionState.get(p.getId());
                if (p.isCreative() || (state != null && state.transformed())) continue;
            }
            best = Math.min(best, entity.distanceToSqr(other));
        }
        return md.range = (float) Math.sqrt(best);
    }

    /** Advances this entity's springs to this frame and returns them. Call once per setupAnim, first. */
    public static Mood mood(AnthroBeastModel<?> m, LivingEntity entity, float limbDistance, float age) {
        Mood md = MOODS.computeIfAbsent(entity, e -> new Mood());
        boolean player = entity instanceof Player;
        boolean dead = entity.deathTime > 0;
        boolean aggressive = !player && !dead && entity instanceof Mob mob && mob.isAggressive();
        boolean swimming = swimming(entity);
        boolean airborne = !entity.onGround() && !entity.isInWater();
        boolean idle = !player && !dead && !aggressive && !swimming && limbDistance < 0.15f && ClientBeastActions.get(entity) == null;
        boolean stalking = entity instanceof LatexBeast beast && beast.isStalking();

        float dt = age - md.lastAge;
        if (Float.isNaN(dt) || dt < 0 || dt > 10) dt = 1000; // first sight of this entity: no easing
        md.lastAge = age;
        md.dt = dt;
        float partial = age - entity.tickCount;
        motion(md, entity, partial, dt);

        float size = Math.max(0.5f, entity.getType().getDimensions().height() * entity.getScale() / 1.95f);
        float pace = md.speed / size; // blocks a tick, for a creature of ordinary height
        float run = md.run.x;
        if (swimming || m.riding || m.crouching || dead) run = 0;
        else if (entity.onGround()) {
            run = player ? (entity.isSprinting() ? Mth.clamp(limbDistance * 1.5f, 0, 1) : 0) : Mth.clamp((pace - (aggressive ? 0.11f : 0.16f)) / 0.05f, 0, 1);
        } else {
            run = unit(run); // in the air (a jump mid-run) it holds what it had
        }
        boolean walking = !dead && !swimming && !m.riding && entity.onGround();

        md.hunt.step(aggressive ? 1 : 0, dt, 0.5f, 1);
        md.idle.step(idle ? 1 : 0, dt, 0.4f, 1);
        md.swim.step(swimming ? 1 : 0, dt, 0.45f, 1);
        md.stalk.step(stalking ? 1 : 0, dt, 0.32f, 1);
        md.air.step(airborne ? 1 : 0, dt, 0.6f, 1);
        md.run.step(run, dt, 0.45f, 1);
        md.gait.step(walking ? Mth.clamp(pace / 0.07f, 0, 1) : 0, dt, 0.55f, 1);
        float drop = duckDrop(entity);
        if (drop > 0) md.duckDrop = drop;
        md.duck.step(drop > 0 ? 1 : 0, dt, 0.4f, 1);
        // not in the middle of an action: eased, so a wing stretch an action cuts short folds away instead of vanishing
        md.calm.step(ClientBeastActions.get(entity) == null ? 1 : 0, dt, 0.5f, 1);

        // the stride follows the ground actually covered, in long steps that lengthen with speed
        if (walking && dt < 10) md.stride += md.speed * dt / ((1.0f + 2.0f * pace) * size) * Mth.PI;
        if (md.stride > Mth.TWO_PI * 64) md.stride -= Mth.TWO_PI * 64;

        // leaning into its own acceleration, banking into turns
        boolean upright = !dead && !swimming && !m.riding && !entity.isSleeping();
        float carried = Mth.clamp(pace / 0.2f, 0, 1);
        md.lean.step(upright ? Mth.clamp((md.vF - md.vSlow) / size * 1.3f, -0.2f, 0.22f) : 0, dt, 0.42f, 1);
        md.bank.step(upright ? Mth.clamp(-md.yawRate * 0.011f * (0.3f + carried) + md.vR / size * 0.5f, -0.2f, 0.2f) : 0, dt, 0.4f, 1);

        // loose parts trail behind and settle late
        md.stream.step(dead ? 0 : Mth.clamp(pace / 0.2f, 0, 1), dt, 0.3f, 0.5f);
        md.tailLift.step(dead ? 0 : Mth.clamp(-md.vY * 1.3f, -0.35f, 0.6f), dt, 0.35f, 0.5f);
        md.ears.step(dead ? 0 : Mth.clamp((md.vF - md.vSlow) * 2.2f - md.vY * 0.6f, -0.3f, 0.55f), dt, 0.55f, 0.38f);
        float sway = dead ? 0 : Mth.clamp(md.yawRate * 0.024f - md.vR * 1.6f, -0.7f, 0.7f);
        for (int i = 0; i < md.tailYaw.length; i++) {
            md.tailYaw[i].step(i == 0 ? sway : md.tailYaw[i - 1].x, dt, 0.42f, 0.5f);
        }

        // attacks: a new swing starts the strike; between swings, being close to something to hit coils it up
        float attack = m.attackTime;
        boolean midStrike = md.striking && md.strikeS < STRIKE_FOLLOW; // one blow at a time: it finishes what it started
        if (attack > 0 && (md.lastAttack <= 0 || attack < md.lastAttack - 0.5f) && !midStrike) {
            md.side = -md.side;
            md.swingStart = age - attack * 6;
            md.coil.set(0);
            System.arraycopy(md.armNow, 0, md.armStart, 0, 4);
            System.arraycopy(md.chNow, 0, md.chFrom, 0, md.chNow.length);
        }
        md.lastAttack = attack;
        md.strikeS = age - md.swingStart;
        md.striking = !player && !dead && md.strikeS >= 0 && md.strikeS < STRIKE_END;
        md.strikeW = !md.striking ? 0 : md.strikeS < STRIKE_FOLLOW ? 1 : 1 - smoother((md.strikeS - STRIKE_FOLLOW) / (STRIKE_END - STRIKE_FOLLOW));
        boolean winding = aggressive && !swimming && !(md.striking && md.strikeS < STRIKE_FOLLOW + 2);
        md.coil.step(winding ? Mth.clamp((4.6f - range(md, entity)) / 2f, 0, 1) : 0, dt, 0.38f, 1);
        return md;
    }

    /** Measures how the entity moved since the last frame: speed along and across its body, its fall, its turning. */
    private static void motion(Mood md, LivingEntity entity, float partial, float dt) {
        double x = Mth.lerp(partial, entity.xo, entity.getX()), y = Mth.lerp(partial, entity.yo, entity.getY()), z = Mth.lerp(partial, entity.zo, entity.getZ());
        float yaw = Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot);
        if (dt > 10) {
            md.vF = md.vR = md.vY = md.speed = md.yawRate = md.vSlow = 0;
        } else if (dt > 0.02f) {
            float vx = (float) (x - md.px) / dt, vy = (float) (y - md.py) / dt, vz = (float) (z - md.pz) / dt;
            if (vx * vx + vz * vz > 4) vx = vz = vy = 0; // teleported
            float rad = yaw * Mth.DEG_TO_RAD, sin = Mth.sin(rad), cos = Mth.cos(rad);
            float k = 1 - (float) Math.exp(-dt / 3f); // smoothed: positions arrive a tick at a time, and unevenly
            md.vF += (-vx * sin + vz * cos - md.vF) * k;
            md.vR += (-vx * cos - vz * sin - md.vR) * k;
            md.vY += (vy - md.vY) * k;
            md.speed = Mth.sqrt(md.vF * md.vF + md.vR * md.vR);
            md.yawRate += (Mth.clamp(Mth.wrapDegrees(yaw - md.yaw) / dt, -40, 40) - md.yawRate) * k;
            md.vSlow += (md.vF - md.vSlow) * (1 - (float) Math.exp(-dt / 7f));
        } else {
            return;
        }
        md.px = x;
        md.py = y;
        md.pz = z;
        md.yaw = yaw;
    }

    public static void animate(AnthroBeastModel<?> m, LivingEntity entity, Mood md, float limbAngle, float limbDistance, float age) {
        reset(m);
        float partial = age - entity.tickCount;
        boolean player = entity instanceof Player;
        boolean dead = entity.deathTime > 0;
        ClientBeastActions.Active action = ClientBeastActions.get(entity);
        float p = action == null ? -1 : Mth.clamp((entity.level().getGameTime() - action.start() + partial) / action.action().duration(), 0, 1);
        float hurt = dead ? 0 : Math.max(0, entity.hurtTime - partial) / 10f;
        md.twist = 0;

        breathe(m, age);
        if (!player && !m.riding) {
            steadyHead(m, md);
            gait(m, md, age);
        }
        if (md.run() > 0) run(m, md.run());
        if (md.swim() > 0) swim(m, age, md.swim());
        if (md.air() > 0 && m.rightWing() != null) fly(m, md.air());
        float drop = md.duck() * md.duckDrop;
        float low = Math.max(md.stalk(), Math.min(1, drop / STALK_DROP));
        if (low > 0) stalk(m, age, limbDistance, low);
        if (drop > STALK_DROP) stoop(m, drop - STALK_DROP);
        if (md.idle() > 0) idleHead(m, entity, age, md.idle());
        float calm = unit(md.calm.x);
        if (md.air() < 1 && md.swim() < 1 && calm > 0) idleWings(m, entity, age, (1 - md.air()) * (1 - md.swim()) * calm);

        if (md.hunt() > 0) hunting(m, entity, md, age, md.hunt());
        else idleJaw(m, entity, age, limbDistance);
        if (!player && !dead) combat(m, md);
        moodParts(m, md, md.hunt(), hurt, age);
        if (hurt > 0) flinch(m, hurt);
        if (md.twist != 0) twistBody(m, md.twist);
        if (!player && !dead) {
            balance(m, md);
            md.armNow[0] = m.rightArm.xRot;
            md.armNow[1] = m.rightArm.zRot;
            md.armNow[2] = m.leftArm.xRot;
            md.armNow[3] = m.leftArm.zRot;
        }

        if (dead) dying(m, entity, dying(entity, partial), age);
        else if (action != null) action(m, entity, action.action(), p, age);
        m.hat.copyFrom(m.head);
    }

    /** How long a goo creature takes to die: long enough to fold up and pour itself onto the floor. */
    public static final int BEAST_DEATH_TICKS = com.latexoutbreak.entity.AbstractLatexBeast.DEATH_TICKS;

    /** How far through dying an entity is, 0 to 1. */
    public static float dying(LivingEntity entity, float partial) {
        float length = entity instanceof com.latexoutbreak.entity.AbstractLatexBeast ? BEAST_DEATH_TICKS : 20;
        return Mth.clamp((entity.deathTime + partial - 1) / (length - 2), 0, 1);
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
        // never quite still: its head drifts, like something listening
        m.head.zRot += (Mth.sin(age * 0.031f + id) * 0.07f + Mth.sin(age * 0.017f + id * 2.3f) * 0.05f) * w;
        m.head.yRot += Mth.sin(age * 0.023f + id * 1.7f) * 0.06f * w;
        if (c < 40) {
            float tilt = Mth.sin(c / 40f * Mth.PI);
            m.head.zRot += tilt * tilt * 0.3f * side * w;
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

    /** Ears pin back and the tail goes up when angry or hurt, and the ears are blown back by its own speed. */
    private static void moodParts(AnthroBeastModel<?> m, Mood md, float hunt, float hurt, float age) {
        float back = Math.max(0.6f * hunt, 0.9f * Math.min(1, hurt * 3)) + md.ears();
        if (back != 0 && m.rightEar() != null) {
            m.rightEar().xRot -= back;
            m.leftEar().xRot -= back;
        }
        List<ModelPart> tail = m.tail();
        if (hunt > 0 && !tail.isEmpty() && m.strain() != Strain.SNAKE) {
            tail.get(0).xRot += 0.45f * hunt;
            tail.get(0).yRot += Mth.sin(age * 0.11f) * 0.22f * hunt; // a slow lash from side to side
            for (int i = 1; i < tail.size(); i++) tail.get(i).yRot += Mth.sin(age * 0.11f - i * 0.7f) * 0.14f * hunt;
        }
    }

    /**
     * The head doesn't follow the game's tick-by-tick turning: it eases into every turn and out of it, so its gaze
     * slides from one thing to the next.
     */
    private static void steadyHead(AnthroBeastModel<?> m, Mood md) {
        md.headYaw.step(m.head.yRot, md.dt, 0.8f, 1);
        md.headPitch.step(m.head.xRot, md.dt, 0.8f, 1);
        m.head.yRot = md.headYaw.x;
        m.head.xRot = md.headPitch.x;
    }

    /**
     * The renderer tips the whole creature into its acceleration and its turns. Its head doesn't go with it: it
     * stays level and pointed where it was looking while the body moves underneath, and the arms hang half-way.
     */
    private static void balance(AnthroBeastModel<?> m, Mood md) {
        float lean = md.lean(), bank = md.bank();
        m.head.xRot -= lean;
        m.head.zRot -= bank;
        m.rightArm.xRot -= lean * 0.5f;
        m.leftArm.xRot -= lean * 0.5f;
        m.rightArm.zRot -= bank * 0.6f;
        m.leftArm.zRot -= bank * 0.6f;
    }

    // ---- movement ----------------------------------------------------------------------------

    /**
     * Walking and running. The thighs reach and trail, the shins fold up as each leg comes through and the feet
     * roll from heel to toe, the hips turn against the shoulders, and the arms swing a beat behind the legs. It
     * replaces the stiff pendulum swing of the biped model; the phase comes from the ground actually covered.
     */
    private static void gait(AnthroBeastModel<?> m, Mood md, float age) {
        float amp = md.gait(), run = md.run(), th = md.stride;
        float s = Mth.sin(th), c = Mth.cos(th);
        if (!m.legless()) {
            float reach = Mth.lerp(run, 0.46f, 0.7f) * amp;
            leg(m, m.rightLeg, true, s, c, reach, run, amp);
            leg(m, m.leftLeg, false, -s, -c, reach, run, amp);
        }
        float swing = Mth.lerp(run, 0.3f, 0.5f) * amp, late = Mth.sin(th - 0.4f);
        float bob = Mth.sin(age * 0.067f) * 0.05f;
        m.rightArm.xRot = swing * late + bob;
        m.leftArm.xRot = -swing * late - bob;
        m.rightArm.zRot += 0.05f * run * amp;
        m.leftArm.zRot -= 0.05f * run * amp;
        md.twist += 0.11f * amp * (0.7f + 0.5f * run) * s;
        m.body.zRot += 0.03f * amp * c;
    }

    /** One leg of the stride. {@code s} is 1 with the leg furthest forward; {@code c} is 1 as it swings through. */
    private static void leg(AnthroBeastModel<?> m, ModelPart leg, boolean right, float s, float c, float reach, float run, float amp) {
        float lift = 0.5f + 0.5f * c;
        lift *= lift;
        boolean digitigrade = m.digitigrade();
        leg.xRot = (digitigrade ? -0.4f : 0) - reach * s - 0.22f * reach * lift;
        if (!digitigrade) return;
        ModelPart shin = leg.getChild(right ? "right_shin" : "left_shin");
        ModelPart foot = shin.getChild(right ? "right_foot" : "left_foot");
        float back = Math.max(0, -s), front = Math.max(0, s);
        shin.xRot += Mth.lerp(run, 0.5f, 0.95f) * amp * lift - 0.15f * amp * front * front;
        foot.xRot += amp * (0.4f * lift + 0.5f * back * back * (1 - lift) - 0.25f * front * front);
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

    /** Leaning into a run. */
    private static void run(AnthroBeastModel<?> m, float run) {
        lean(m, 0.45f * run);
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

    /** Claws raised and reaching while it hunts, pawing the air in time with its stride; its head tips slowly. */
    private static void hunting(AnthroBeastModel<?> m, LivingEntity entity, Mood md, float age, float w) {
        jaw(m, (0.18f + Mth.sin(age * 0.23f) * 0.1f) * w); // a snarl
        float sway = Mth.sin(age * 0.09f) * 0.05f;
        float paw = 0.2f * md.gait() * Mth.sin(md.stride - 0.5f);
        m.rightArm.xRot = Mth.lerp(w, m.rightArm.xRot, -1.25f + sway + paw);
        m.leftArm.xRot = Mth.lerp(w, m.leftArm.xRot, -1.25f - sway - paw);
        m.rightArm.zRot -= 0.12f * w;
        m.leftArm.zRot += 0.12f * w;
        if (!(entity instanceof Player)) {
            int id = entity.getId();
            m.head.zRot += (Mth.sin(age * 0.045f + id) * 0.13f + Mth.sin(age * 0.019f + id * 1.3f) * 0.06f) * w;
        }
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

    /**
     * Attacks, in three parts that run into one another. Near something to hit, the creature coils: the arm (or
     * head, or tail) it'll strike with draws slowly back. The swing itself releases that in a couple of ticks and
     * carries on through, well past the target. Then it drifts back, and the next coil is already starting with
     * the other arm. Each move has a wound-up pose, a pose at the hit and one at the end of the follow-through.
     */
    private static void combat(AnthroBeastModel<?> m, Mood md) {
        float c = unit(md.coil.x);
        java.util.Arrays.fill(md.chAcc, 0);
        if (c > 0) move(m, md, attackFor(m.strain(), -md.side), -md.side, c, false);
        if (md.striking) {
            // whatever it was doing when the blow started, it eases out of rather than drops
            float held = 1 - smoother(md.strikeS / 6f);
            if (held > 0) {
                m.rightArm.xRot = Mth.lerp(held, m.rightArm.xRot, md.armStart[0]);
                m.rightArm.zRot = Mth.lerp(held, m.rightArm.zRot, md.armStart[1]);
                m.leftArm.xRot = Mth.lerp(held, m.leftArm.xRot, md.armStart[2]);
                m.leftArm.zRot = Mth.lerp(held, m.leftArm.zRot, md.armStart[3]);
            }
            java.util.Arrays.fill(md.chUsed, false);
            move(m, md, attackFor(m.strain(), md.side), md.side, 0, true);
            for (int id = 0; id < CHANNELS; id++) {
                if (md.chUsed[id] || md.chFrom[id] == 0 || held <= 0) continue;
                float v = held * md.chFrom[id];
                md.chAcc[id] += v;
                put(m, md, id, v);
            }
        }
        System.arraycopy(md.chAcc, 0, md.chNow, 0, CHANNELS);
    }

    /** The things a move pushes about, besides the arms: each is an offset from the creature's ordinary pose. */
    private static final int TWIST = 0, LEAN = 1, HEAD_Z = 2, JAW = 3, HEAD_X = 4, PITCH = 5, SNOUT = 6, HAIR = 7, TENTACLE = 8,
            TAIL = 9, WING = 10, CHANNELS = 11;

    private static void put(AnthroBeastModel<?> m, Mood md, int id, float v) {
        switch (id) {
            case TWIST -> md.twist += v;
            case LEAN -> lean(m, v);
            case HEAD_Z -> m.head.z += v;
            case JAW -> jaw(m, v);
            case HEAD_X -> m.head.xRot += v;
            case PITCH -> pitchBody(m, v);
            case SNOUT -> { if (m.head.hasChild("snout")) m.head.getChild("snout").z += v; }
            case HAIR -> { for (ModelPart h : m.hair()) h.xRot += v; }
            case TENTACLE -> { for (ModelPart t : m.tentacles()) t.xRot += v; }
            case TAIL -> { for (int i = 0; i < m.tail().size(); i++) m.tail().get(i).yRot += v * (i == 0 ? 1 : 0.6f); }
            case WING -> {
                if (m.rightWing() != null) {
                    m.rightWing().zRot += v;
                    m.leftWing().zRot -= v;
                }
            }
            default -> { }
        }
    }

    /**
     * One channel of a move. Coiling ({@code strike} false) it's the wound-up value scaled by how coiled it is;
     * striking, it runs from wherever that channel was when the blow began (part-coiled, or still coming back from
     * the last blow) through the hit to the follow-through, and fades out.
     */
    private static float ch(Mood md, int id, boolean strike, float c, float wound, float hit, float through, float sign) {
        float v;
        if (strike) {
            md.chUsed[id] = true;
            v = md.strikeW * curve(md.strikeS, md.chFrom[id], hit * sign, through * sign);
        } else {
            v = wound * sign * c;
        }
        md.chAcc[id] += v;
        return v;
    }

    private static void ch(AnthroBeastModel<?> m, Mood md, int id, boolean strike, float c, float wound, float hit, float through) {
        put(m, md, id, ch(md, id, strike, c, wound, hit, through, 1));
    }

    /** The same for a limb, which has a pose of its own to leave from and come back to. */
    private static float limb(Mood md, boolean strike, float c, float now, float start, float wound, float hit, float through) {
        return strike ? Mth.lerp(md.strikeW, now, curve(md.strikeS, start, hit, through)) : Mth.lerp(c, now, wound);
    }

    /** side: which arm claws (1 right, -1 left); it alternates from one swing to the next. */
    private static void move(AnthroBeastModel<?> m, Mood md, Attack attack, int side, float c, boolean strike) {
        switch (attack) {
            case CLAW -> {
                boolean right = side > 0;
                ModelPart arm = right ? m.rightArm : m.leftArm;
                // Up and out to the side, then down across the front of the chest and on past the hip. A negative
                // roll leans the right arm away from the head while it's raised, and across the body once it
                // points forward.
                arm.xRot = limb(md, strike, c, arm.xRot, md.armStart[right ? 0 : 2], -2.55f, -0.8f, 0.3f);
                arm.zRot = limb(md, strike, c, arm.zRot, md.armStart[right ? 1 : 3], -0.4f * side, -0.7f * side, 0.15f * side);
                put(m, md, TWIST, ch(md, TWIST, strike, c, 0.28f, -0.5f, -0.22f, side));
                ch(m, md, LEAN, strike, c, 0.18f, 0.42f, 0.2f);
                ch(m, md, HEAD_Z, strike, c, -0.6f, -1.5f, -0.5f);
                ch(m, md, JAW, strike, c, 0.4f, 0.55f, 0.3f);
            }
            case BITE -> {
                float open = ch(md, JAW, strike, c, 0.95f, -0.2f, 0.25f, 1);
                if (strike && m.jaw() != null) m.jaw().xRot = Mth.lerp(md.strikeW, m.jaw().xRot, Math.max(0.03f, open)); // snaps shut
                else jaw(m, open);
                ch(m, md, HEAD_Z, strike, c, 1.6f, -4.2f, -1.5f);
                ch(m, md, HEAD_X, strike, c, -0.32f, 0.42f, 0.15f);
                ch(m, md, PITCH, strike, c, -0.1f, 0.28f, 0.1f);
                float reach = strike ? md.strikeW : c;
                m.rightArm.xRot = Mth.lerp(reach, m.rightArm.xRot, Math.min(m.rightArm.xRot, -1.45f));
                m.leftArm.xRot = Mth.lerp(reach, m.leftArm.xRot, Math.min(m.leftArm.xRot, -1.45f));
                ch(m, md, SNOUT, strike, c, 0, -0.8f, -0.2f);
            }
            case HEADBUTT -> {
                ch(m, md, JAW, strike, c, 0.3f, 0, 0.1f);
                ch(m, md, HEAD_X, strike, c, -0.4f, 1.05f, 0.4f);
                ch(m, md, HEAD_Z, strike, c, 1, -2.5f, -0.8f);
                ch(m, md, PITCH, strike, c, -0.12f, 0.4f, 0.15f);
            }
            case LASH -> {
                m.rightArm.xRot = limb(md, strike, c, m.rightArm.xRot, md.armStart[0], -2.6f, 0.25f, -0.5f);
                m.leftArm.xRot = limb(md, strike, c, m.leftArm.xRot, md.armStart[2], -2.6f, 0.25f, -0.5f);
                ch(m, md, HAIR, strike, c, -0.6f, 0.9f, 0.3f);
                ch(m, md, TENTACLE, strike, c, 0.4f, -0.6f, -0.2f);
                ch(m, md, PITCH, strike, c, -0.1f, 0.2f, 0.05f);
            }
            case TAIL_WHIP -> {
                ch(m, md, JAW, strike, c, 0.4f, 0.5f, 0.3f);
                ch(m, md, TWIST, strike, c, 0.5f, -0.95f, -0.35f);
                List<ModelPart> tail = m.tail();
                for (int i = 0; i < tail.size(); i++) {
                    // the whip runs down the tail: each segment is a little behind the one before
                    float lash = strike ? md.strikeW * curve(md.strikeS - i * 0.7f, md.chFrom[TAIL], -1.1f, -0.4f) : 0.35f * c;
                    tail.get(i).yRot += lash * (i == 0 ? 1 : 0.6f);
                    if (i == 0) md.chAcc[TAIL] += lash;
                }
                if (strike) md.chUsed[TAIL] = true;
                ch(m, md, WING, strike, c, 0.9f, 0.9f, 0.5f); // wings lift out of the tail's way
            }
        }
    }

    /**
     * The path of a strike: from {@code p0} it's already moving fast, passes through {@code p1} at the hit without
     * slowing, and eases to rest at {@code p2}, the end of the follow-through.
     */
    private static float curve(float s, float p0, float p1, float p2) {
        if (s <= 0) return p0;
        if (s >= STRIKE_FOLLOW) return p2;
        float m1 = (p2 - p0) / STRIKE_FOLLOW;
        if (s < STRIKE_PEAK) return hermite(s / STRIKE_PEAK, p0, 1.6f * (p1 - p0), p1, m1 * STRIKE_PEAK);
        float rest = STRIKE_FOLLOW - STRIKE_PEAK;
        return hermite((s - STRIKE_PEAK) / rest, p1, m1 * rest, p2, 0);
    }

    private static float hermite(float u, float a, float ma, float b, float mb) {
        float u2 = u * u, u3 = u2 * u;
        return (2 * u3 - 3 * u2 + 1) * a + (u3 - 2 * u2 + u) * ma + (-2 * u3 + 3 * u2) * b + (u3 - u2) * mb;
    }

    /** Turns the torso, carrying the shoulders around with it like vanilla's attack swing does. */
    private static void twistBody(AnthroBeastModel<?> m, float yaw) {
        float sin = Mth.sin(yaw) * 5f, cos = (1 - Mth.cos(yaw)) * 5f;
        m.body.yRot += yaw;
        m.rightArm.z += sin;
        m.rightArm.x += cos;
        m.leftArm.z -= sin;
        m.leftArm.x -= cos;
        m.rightArm.yRot += yaw;
        m.leftArm.yRot += yaw;
    }

    /** Recoils from a hit: head snaps back, arms fly out. h runs 1 to 0. */
    private static void flinch(AnthroBeastModel<?> m, float h) {
        float f = h * h * (3 - 2 * h);
        jaw(m, 0.55f * f); // a yelp
        m.head.xRot -= 0.4f * f;
        m.head.z += 1.2f * f;
        pitchBody(m, -0.12f * f);
        m.rightArm.zRot += 0.45f * f;
        m.leftArm.zRot -= 0.45f * f;
        m.hat.copyFrom(m.head);
    }

    /**
     * Dying, slowly and all in one movement. The hit arches it back with its arms drifting up and out; then its
     * legs fold under it and it sinks to its knees, tipping forward, head rolling onto one shoulder; and by then it
     * has begun to pour itself onto the floor (the melt is the renderer's squash). d runs 0 to 1.
     */
    private static void dying(AnthroBeastModel<?> m, LivingEntity entity, float d, float age) {
        float side = (entity.getId() & 1) == 0 ? 1 : -1;
        float arch = smoother(d / 0.28f);
        float fold = smoother((d - 0.2f) / 0.5f);
        float limp = smoother((d - 0.08f) / 0.6f);
        float up = arch * (1 - fold);
        jaw(m, 0.2f + 0.45f * arch);

        if (!m.legless()) {
            boolean digitigrade = m.digitigrade();
            float sink = (digitigrade ? 7.5f : 1.6f) * fold;
            for (ModelPart part : new ModelPart[]{m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg}) part.y += sink;
            m.rightLeg.xRot = Mth.lerp(fold, m.rightLeg.xRot, digitigrade ? -1.3f : -0.15f);
            m.leftLeg.xRot = Mth.lerp(fold, m.leftLeg.xRot, digitigrade ? -1.2f : 0.1f);
            m.rightLeg.zRot += (digitigrade ? 0.14f : 0.5f) * fold;
            m.leftLeg.zRot -= (digitigrade ? 0.14f : 0.5f) * fold;
            if (digitigrade) {
                ModelPart rs = m.rightLeg.getChild("right_shin"), ls = m.leftLeg.getChild("left_shin");
                rs.xRot += 1.6f * fold;
                ls.xRot += 1.5f * fold;
                rs.getChild("right_foot").xRot += 0.85f * fold;
                ls.getChild("left_foot").xRot += 0.85f * fold;
            }
        }
        pitchBody(m, -0.3f * up + (m.legless() ? 0.35f : 0.6f) * fold);
        m.body.zRot += 0.1f * side * fold + Mth.sin(age * 0.21f) * 0.04f * up;

        m.head.xRot = Mth.lerp(fold, Mth.lerp(arch, m.head.xRot, -0.55f), 0.85f);
        m.head.yRot *= 1 - limp;
        m.head.zRot += 0.5f * side * limp;
        m.rightArm.xRot = Mth.lerp(fold, Mth.lerp(arch, m.rightArm.xRot, -0.7f), 0.3f);
        m.leftArm.xRot = Mth.lerp(fold, Mth.lerp(arch, m.leftArm.xRot, -0.55f), 0.4f);
        m.rightArm.zRot += 0.8f * up + 0.2f * fold;
        m.leftArm.zRot -= 0.8f * up + 0.2f * fold;

        List<ModelPart> tail = m.tail();
        if (!tail.isEmpty() && m.strain() != Strain.SNAKE) {
            tail.get(0).xRot -= 0.45f * limp;
            for (int i = 1; i < tail.size(); i++) tail.get(i).xRot -= 0.12f * limp;
        }
        if (m.rightEar() != null) {
            m.rightEar().zRot -= 0.5f * limp;
            m.leftEar().zRot += 0.5f * limp;
        }
        if (m.rightWing() != null) {
            m.rightWing().zRot -= 0.35f * limp;
            m.leftWing().zRot += 0.35f * limp;
        }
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

    /** Like {@link #smooth}, but it starts and stops more gently still (no jolt of acceleration at either end). */
    private static float smoother(float t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * t * (t * (t * 6 - 15) + 10);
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
