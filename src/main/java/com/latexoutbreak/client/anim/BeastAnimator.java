package com.latexoutbreak.client.anim;

import com.latexoutbreak.anim.BeastAction;
import com.latexoutbreak.client.model.AnthroBeastModel;
import com.latexoutbreak.entity.LatexBeast;
import com.latexoutbreak.infection.Strain;
import java.util.List;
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

    /** Mobs swing for 6 ticks. */
    private static final float SWING_TICKS = 6f;

    /** Whether to pose this entity sitting: pets told to sit, or players using the sit emote. */
    public static boolean sitting(LivingEntity entity, float limbDistance) {
        if (ClientBeastActions.progress(entity, BeastAction.SIT, 0) < 0) return false;
        if (limbDistance > 0.15f || !entity.onGround() || entity.isInWater()) {
            ClientBeastActions.stop(entity); // walking off ends the sit
            return false;
        }
        return true;
    }

    public static void animate(AnthroBeastModel<?> m, LivingEntity entity, float limbAngle, float limbDistance, float age) {
        reset(m);
        float partial = age - entity.tickCount;
        boolean player = entity instanceof Player;
        boolean aggressive = !player && entity instanceof Mob mob && mob.isAggressive();
        ClientBeastActions.Active action = ClientBeastActions.get(entity);
        float p = action == null ? -1 : Mth.clamp((entity.level().getGameTime() - action.start() + partial) / action.action().duration(), 0, 1);

        breathe(m, age);
        if (entity.deathTime > 0) {
            dying(m, (entity.deathTime + partial) / 20f);
            return;
        }

        boolean swimming = entity.isInWater() && !entity.onGround() && !(player && entity.isVisuallySwimming());
        if (swimming) swim(m, entity, age);
        else run(m, entity, limbDistance, player);

        if (entity instanceof LatexBeast beast && beast.isStalking()) stalk(m, age, limbDistance);
        if (!player && action == null && !aggressive && limbDistance < 0.15f && !swimming) idleHead(m, entity, age);
        if (!entity.onGround() || swimming || action != null) { /* wings busy */ } else idleWings(m, entity, age);

        if (aggressive) hunting(m, age);
        else idleJaw(m, entity, age, limbDistance);
        if (!player && m.attackTime > 0) attack(m, entity, age);
        moodParts(m, aggressive, entity.hurtTime > 0, age);
        if (entity.hurtTime > 0) flinch(m, Math.max(0, entity.hurtTime - partial) / 10f);

        if (action != null) action(m, entity, action.action(), p, age);
    }

    // ---- reset -------------------------------------------------------------------------------

    /** Clear what HumanoidModel doesn't reset itself, so nothing from last frame leaks in. */
    private static void reset(AnthroBeastModel<?> m) {
        m.head.zRot = 0;
        m.head.z = 0;
        m.head.x = 0;
        m.body.zRot = 0;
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
    private static void idleHead(AnthroBeastModel<?> m, LivingEntity entity, float age) {
        int id = entity.getId();
        float c = (age + id * 37) % 260f;
        float side = (id & 1) == 0 ? 1 : -1;
        if (c < 40) {
            m.head.zRot += Mth.sin(c / 40f * Mth.PI) * 0.32f * side;
        } else if (c >= 100 && c < 135) {
            float env = window(c, 100, 135, 6);
            m.head.xRot += (0.45f + Mth.sin(c * 1.7f) * 0.1f) * env;
            m.head.z -= 1.0f * env;
        } else if (c >= 180 && c < 230) {
            m.head.yRot += Mth.sin((c - 180) / 50f * Mth.TWO_PI) * 0.7f;
        }
    }

    /** Folded wings now and then stretch out and settle again. */
    private static void idleWings(AnthroBeastModel<?> m, LivingEntity entity, float age) {
        if (m.rightWing() == null) return;
        float c = (age + entity.getId() * 53) % 420f;
        if (c >= 50) return;
        float env = Mth.sin(c / 50f * Mth.PI);
        m.rightWing().yRot -= 0.55f * env;
        m.leftWing().yRot += 0.55f * env;
        m.rightWing().zRot += 0.35f * env;
        m.leftWing().zRot -= 0.35f * env;
    }

    /** Ears pin back and the tail goes up when angry or hurt. */
    private static void moodParts(AnthroBeastModel<?> m, boolean aggressive, boolean hurt, float age) {
        float back = hurt ? 0.9f : aggressive ? 0.6f : 0;
        if (back > 0 && m.rightEar() != null) {
            m.rightEar().xRot -= back;
            m.leftEar().xRot -= back;
        }
        List<ModelPart> tail = m.tail();
        if (aggressive && !tail.isEmpty() && m.strain() != Strain.SNAKE) {
            tail.get(0).xRot += 0.45f;
            tail.get(0).yRot += Mth.sin(age * 0.5f) * 0.15f;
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

    /** Leaning into a run, arms pumping harder. */
    private static void run(AnthroBeastModel<?> m, LivingEntity entity, float limbDistance, boolean player) {
        if (!entity.onGround() || m.riding || m.crouching) return;
        float run = player ? (entity.isSprinting() ? Mth.clamp(limbDistance * 1.5f, 0, 1) : 0)
                : Mth.clamp((limbDistance - 0.45f) / 0.4f, 0, 1);
        if (run <= 0) return;
        lean(m, 0.45f * run);
        m.rightArm.xRot *= 1 + 0.4f * run;
        m.leftArm.xRot *= 1 + 0.4f * run;
    }

    /** Breaststroke arms and flutter-kicking legs; sharks sweep their tails. */
    private static void swim(AnthroBeastModel<?> m, LivingEntity entity, float age) {
        float t = age * 0.22f;
        float stroke = Mth.sin(t);
        m.rightArm.xRot = -2.7f + stroke * 0.35f;
        m.leftArm.xRot = -2.7f + stroke * 0.35f;
        m.rightArm.zRot = 0.25f + Math.max(0, stroke) * 1.1f;
        m.leftArm.zRot = -0.25f - Math.max(0, stroke) * 1.1f;
        m.rightLeg.xRot = Mth.sin(t * 2) * 0.5f;
        m.leftLeg.xRot = -Mth.sin(t * 2) * 0.5f;
        List<ModelPart> tail = m.tail();
        for (int i = 0; i < tail.size(); i++) tail.get(i).yRot += Mth.sin(t * 1.5f - i * 0.7f) * 0.35f;
    }

    /** Low and slow, shoulders rolling: a cat stalking prey. */
    private static void stalk(AnthroBeastModel<?> m, float age, float limbDistance) {
        lean(m, 1.15f);
        m.head.xRot -= 0.45f; // eyes stay on the prey
        float roll = Mth.sin(age * 0.35f) * Math.min(1, limbDistance * 3) * 0.12f;
        m.body.zRot += roll;
        m.rightArm.xRot = -0.9f + Mth.sin(age * 0.35f) * 0.3f;
        m.leftArm.xRot = -0.9f - Mth.sin(age * 0.35f) * 0.3f;
        if (!m.tail().isEmpty()) {
            m.tail().get(0).xRot += 0.5f;
            for (int i = 1; i < m.tail().size(); i++) m.tail().get(i).yRot += Mth.sin(age * 0.6f - i) * 0.2f; // tip twitches
        }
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
    private static void hunting(AnthroBeastModel<?> m, float age) {
        jaw(m, 0.18f + Mth.sin(age * 0.23f) * 0.1f); // a snarl
        float sway = Mth.sin(age * 0.09f) * 0.05f;
        m.rightArm.xRot = Math.min(m.rightArm.xRot, -1.25f + sway);
        m.leftArm.xRot = Math.min(m.leftArm.xRot, -1.25f - sway);
        m.rightArm.zRot -= 0.12f;
        m.leftArm.zRot += 0.12f;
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

    private static void attack(AnthroBeastModel<?> m, LivingEntity entity, float age) {
        float a = m.attackTime;
        // Alternate sides from one swing to the next.
        int swing = Mth.floor((age - a * SWING_TICKS) / 8f) + entity.getId();
        int side = (swing & 1) == 0 ? 1 : -1;
        float[] T = {0f, 0.35f, 0.6f, 1f};
        switch (attackFor(m.strain(), side)) {
            case CLAW -> {
                jaw(m, kf(a, T, 0.2f, 0.45f, 0.3f, 0.2f));
                float body = kf(a, T, 0, 0.25f, -0.4f, 0) * side;
                twistBody(m, body);
                ModelPart arm = side > 0 ? m.rightArm : m.leftArm;
                arm.xRot = kf(a, T, -1.25f, -2.9f, -0.3f, -1.25f);
                arm.zRot = kf(a, T, 0, 0.45f, -0.7f, 0) * side;
            }
            case BITE -> {
                jaw(m, kf(a, T, 0.2f, 0.9f, 0.05f, 0.2f)); // wide open, then snaps shut
                m.head.z += kf(a, T, 0, 1.5f, -3.5f, 0);
                m.head.xRot += kf(a, T, 0, -0.35f, 0.45f, 0);
                m.body.xRot += kf(a, T, 0, -0.05f, 0.25f, 0);
                m.rightArm.xRot = Math.min(m.rightArm.xRot, -1.4f);
                m.leftArm.xRot = Math.min(m.leftArm.xRot, -1.4f);
                if (m.head.hasChild("snout")) m.head.getChild("snout").z += kf(a, T, 0, 0, -0.8f, 0);
            }
            case HEADBUTT -> {
                jaw(m, kf(a, T, 0.1f, 0.35f, 0, 0.1f));
                m.head.xRot += kf(a, T, 0, -0.35f, 1.05f, 0);
                m.head.z += kf(a, T, 0, 1, -2, 0);
                m.body.xRot += kf(a, T, 0, -0.1f, 0.35f, 0);
            }
            case LASH -> {
                m.rightArm.xRot = kf(a, T, -1, -2.7f, 0.2f, -1);
                m.leftArm.xRot = kf(a, T, -1, -2.7f, 0.2f, -1);
                for (ModelPart h : m.hair()) h.xRot += kf(a, T, 0, -0.6f, 0.8f, 0);
                for (ModelPart t : m.tentacles()) t.xRot += kf(a, T, 0, 0.4f, -0.5f, 0);
            }
            case TAIL_WHIP -> {
                jaw(m, kf(a, T, 0.2f, 0.5f, 0.3f, 0.2f));
                twistBody(m, kf(a, T, 0, 0.5f, -0.9f, 0));
                m.head.yRot -= kf(a, T, 0, 0.3f, -0.4f, 0);
                List<ModelPart> tail = m.tail();
                for (int i = 0; i < tail.size(); i++) tail.get(i).yRot += kf(a, T, 0, 0.35f, -1.1f, 0) * (i == 0 ? 1 : 0.6f);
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
        m.body.xRot -= 0.12f * f;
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
                m.body.xRot -= 0.12f * env;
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
                m.rightArm.zRot += 0.5f * env;
                m.leftArm.zRot -= 0.5f * env;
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
                m.body.xRot -= 0.15f * env;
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
                m.body.xRot += kf(p, T, 0, -0.15f, 0.12f, 0);
            }
            case TRANSFORM -> {
                // Writhing as the goo spreads; settles at the end.
                float env = ramp(p, 0.05f, 0.15f);
                jaw(m, (0.3f + Mth.sin(age * 0.6f) * 0.25f) * env);
                m.rightArm.zRot += Mth.sin(age * 1.7f) * 0.3f * env;
                m.leftArm.zRot -= Mth.sin(age * 1.9f + 1) * 0.3f * env;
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
                m.body.xRot -= 0.15f * env;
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
