package com.latexoutbreak.client.model;

import com.latexoutbreak.client.anim.BeastAnimator;
import com.latexoutbreak.infection.Strain;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

/**
 * One humanoid-animal rig shared by every latex creature and by transformed players. The geometry comes from
 * {@link BeastModels} (generated); this class finds the optional parts (tails, ears, wings, tentacles, digitigrade
 * legs) by name and animates them on top of the normal biped animation.
 */
public class AnthroBeastModel<T extends LivingEntity> extends HumanoidModel<T> {
    private final Strain strain;
    private final List<ModelPart> tail = new ArrayList<>();
    private final List<ModelPart> tentacles = new ArrayList<>();
    private final List<ModelPart> hair = new ArrayList<>();
    private final ModelPart rightEar, leftEar, rightWing, leftWing, rightWingTip, leftWingTip;
    /** A hinged lower jaw (a child of the snout), if the model has one. */
    private final ModelPart jaw;
    /** Painted faces laid over the eyes: closed, angry and hurt. At most one shows at a time; null if absent. */
    private final ModelPart lids, faceAngry, faceHurt;
    private final boolean digitigrade;
    /** Ears, horns, tails, wings, fins...: what a hybrid takes from its second strain. See {@link #features()}. */
    private final List<ModelPart> features = new ArrayList<>();
    private final List<ModelPart> lowerBody = new ArrayList<>();

    private static final String[] HEAD_FEATURES = {"right_ear", "left_ear", "right_horn", "left_horn", "right_antler",
            "left_antler", "right_brow", "left_brow", "hood", "mantle", "whiskers", "hair_0", "hair_1", "hair_2", "hair_3"};
    /** Fur that belongs to the face itself (cheeks, the tuft between the ears): a hybrid keeps its own. */
    private static final String[] HEAD_FUR = {"right_cheek", "left_cheek", "tuft"};
    private static final String[] BODY_FEATURES = {"chest_fluff", "dorsal_fin", "spines", "right_wing", "left_wing"};
    private static final String[] ARM_FEATURES = {"right_arm_fin", "left_arm_fin"};

    public AnthroBeastModel(ModelPart root, Strain strain) {
        super(root, RenderType::entityCutoutNoCull);
        this.strain = strain;
        ModelPart p = body;
        while (p.hasChild("tail_" + (tail.size() + 1))) {
            p = p.getChild("tail_" + (tail.size() + 1));
            tail.add(p);
        }
        for (int i = 0; body.hasChild("tentacle_" + i); i++) {
            ModelPart t = body.getChild("tentacle_" + i);
            tentacles.add(t);
            tentacles.add(t.getChild("tentacle_" + i + "_low"));
        }
        for (int i = 0; head.hasChild("hair_" + i); i++) hair.add(head.getChild("hair_" + i));
        rightEar = optional(head, "right_ear");
        leftEar = optional(head, "left_ear");
        rightWing = optional(body, "right_wing");
        leftWing = optional(body, "left_wing");
        rightWingTip = rightWing == null ? null : rightWing.getChild("right_wing_tip");
        leftWingTip = leftWing == null ? null : leftWing.getChild("left_wing_tip");
        digitigrade = rightLeg.hasChild("right_shin");
        ModelPart snout = optional(head, "snout");
        jaw = snout == null ? null : optional(snout, "jaw");
        lids = optional(head, "lids");
        faceAngry = optional(head, "face_angry");
        faceHurt = optional(head, "face_hurt");

        for (String n : HEAD_FEATURES) if (head.hasChild(n)) features.add(head.getChild(n));
        for (String n : BODY_FEATURES) if (body.hasChild(n)) features.add(body.getChild(n));
        if (rightArm.hasChild(ARM_FEATURES[0])) features.add(rightArm.getChild(ARM_FEATURES[0]));
        if (leftArm.hasChild(ARM_FEATURES[1])) features.add(leftArm.getChild(ARM_FEATURES[1]));
        if (body.hasChild("tail_1")) lowerBody.add(body.getChild("tail_1"));
        for (int i = 0; body.hasChild("tentacle_" + i); i++) lowerBody.add(body.getChild("tentacle_" + i));
    }

    /** Set by the renderer: draw without the red hurt tint (a creature part-way through its long death). */
    public boolean plain;

    @Override
    public void renderToBuffer(com.mojang.blaze3d.vertex.PoseStack pose, com.mojang.blaze3d.vertex.VertexConsumer buffer, int light, int overlay, int color) {
        super.renderToBuffer(pose, buffer, light, plain ? net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY : overlay, color);
    }

    public Strain strain() { return strain; }
    public List<ModelPart> tail() { return tail; }
    public List<ModelPart> tentacles() { return tentacles; }
    public List<ModelPart> hair() { return hair; }
    public ModelPart rightEar() { return rightEar; }
    public ModelPart leftEar() { return leftEar; }
    public ModelPart rightWing() { return rightWing; }
    public ModelPart leftWing() { return leftWing; }
    public ModelPart jaw() { return jaw; }
    public ModelPart lids() { return lids; }
    /** Legs with a raised heel: a thigh, a shin slanting back and a foot (anything with a shin part). */
    public boolean digitigrade() { return digitigrade; }

    /** True for forms whose tail or tentacles replace their legs (snakes, squids). */
    public boolean legless() { return strain == Strain.SNAKE || strain == Strain.SQUID; }

    /** The decorative parts a hybrid can swap: ears, horns, hoods, fins, wings and so on (not tails). */
    public List<ModelPart> features() { return features; }

    /** The tail chain and tentacles hanging from the body. */
    public List<ModelPart> lowerBody() { return lowerBody; }

    /** The parts every form has: head, snout, torso and limbs. */
    public List<ModelPart> core() {
        List<ModelPart> core = new ArrayList<>(List.of(head, body, rightArm, leftArm, rightLeg, leftLeg));
        if (head.hasChild("snout")) core.add(head.getChild("snout"));
        for (String n : HEAD_FUR) if (head.hasChild(n)) core.add(head.getChild(n));
        if (lids != null) core.add(lids);
        if (faceAngry != null) core.add(faceAngry);
        if (faceHurt != null) core.add(faceHurt);
        if (rightLeg.hasChild("right_shin")) {
            ModelPart rs = rightLeg.getChild("right_shin"), ls = leftLeg.getChild("left_shin");
            core.add(rs);
            core.add(ls);
            if (rs.hasChild("right_foot")) core.add(rs.getChild("right_foot"));
            if (ls.hasChild("left_foot")) core.add(ls.getChild("left_foot"));
        }
        return core;
    }

    private static ModelPart optional(ModelPart parent, String name) {
        return parent.hasChild(name) ? parent.getChild(name) : null;
    }

    @Override
    public void setupAnim(T entity, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
        if (entity instanceof net.minecraft.world.entity.TamableAnimal pet && pet.isInSittingPose()) riding = true;
        if (BeastAnimator.sitting(entity, limbDistance)) riding = true;
        // Creatures have their own attacks (BeastAnimator), so vanilla's arm swing is left out for them;
        // it would fight with them and jerk the other arm. Players keep it for mining and hitting.
        float swing = attackTime;
        if (!(entity instanceof Player)) attackTime = 0;
        super.setupAnim(entity, limbAngle, limbDistance, age, headYaw, headPitch);
        attackTime = swing;
        BeastAnimator.Mood mood = BeastAnimator.mood(this, entity, limbDistance, age);

        if (riding) {
            // Legs flat out in front, so a creature sitting on the floor rests on them instead of sinking in.
            rightLeg.xRot = -1.52f;
            leftLeg.xRot = -1.52f;
        } else {
            // Vanilla's stride reaches 80 degrees each way at a sprint: near splits, and it drives the legs
            // through tails and wings. Shorten it the faster they go; a walk is untouched.
            float stride = 1 - 0.3f * Mth.clamp(limbDistance * 1.6f - 0.6f, 0, 1);
            rightLeg.xRot *= stride;
            leftLeg.xRot *= stride;
        }
        if (digitigrade) {
            for (ModelPart leg : new ModelPart[]{rightLeg, leftLeg}) {
                ModelPart shin = leg.getChild(leg == rightLeg ? "right_shin" : "left_shin");
                ModelPart foot = shin.getChild(leg == rightLeg ? "right_foot" : "left_foot");
                shin.resetPose();
                foot.resetPose();
                if (riding) {
                    // Sitting: the leg straightens out along the ground, toes up, rather than folding under it.
                    shin.xRot = 0.08f;
                    foot.xRot = -0.25f;
                } else {
                    // Thighs tilt forward, shins back: the bent "animal leg" stance.
                    leg.xRot -= 0.4f;
                    leg.y -= 0.3f;
                }
            }
        }

        animateTail(mood, limbAngle, limbDistance, age);
        animateEars(age);
        animateWings(mood, limbDistance, age);
        animateTentacles(limbAngle, limbDistance, age);
        expression(entity, age);
        BeastAnimator.animate(this, entity, mood, limbAngle, limbDistance, age);
        // Hair tentacles hang down whichever way the head tips, instead of swinging into the back.
        for (ModelPart h : hair) h.xRot = Math.max(0.1f, h.xRot - Mth.clamp(head.xRot, -1.3f, 0.8f) * 0.85f);
    }

    /**
     * Picks the face: squeezed shut when hurt or dying, eyes closed while blinking or asleep, brows down when
     * hunting or attacking, otherwise the plain painted face. Each creature blinks on its own rhythm.
     */
    private void expression(T entity, float age) {
        if (lids == null) return;
        int id = entity.getId();
        float period = 70 + (id * 17 & 31);
        float c = (age + id * 23) % period;
        boolean closed = c < 2.5f || entity.isSleeping();
        if (!closed && (id & 3) == 0 && c >= 5 && c < 7) closed = true; // a quick double blink now and then
        boolean hurt = entity.hurtTime > 0 || entity.deathTime > 0;
        boolean angry = entity instanceof Mob mob ? mob.isAggressive() : attackTime > 0;
        lids.visible = closed && !hurt;
        if (faceHurt != null) faceHurt.visible = hurt;
        if (faceAngry != null) faceAngry.visible = angry && !hurt && !closed;
    }

    private void animateTail(BeastAnimator.Mood mood, float limbAngle, float limbDistance, float age) {
        for (ModelPart t : tail) t.resetPose();
        if (tail.isEmpty()) return;
        if (strain == Strain.SNAKE) {
            // Slither: a wave travels down the body. The first ground segment swings with yaw,
            // the rest lie flat, so for them a sideways swing is a roll.
            float speed = 0.25f + limbDistance;
            for (int i = 1; i < tail.size(); i++) {
                float wave = Mth.sin(limbAngle * 0.6f + age * 0.08f - i * 0.9f) * 0.35f * speed;
                if (i == 1) tail.get(i).yRot += wave;
                else tail.get(i).zRot += wave;
            }
            return;
        }
        // The tail is carried by springs: it streams out behind at a run, clear of the legs, floats up in a fall,
        // swings wide of a turn, and takes a moment to settle once the body has stopped. Under that, a slow sway.
        float speed = mood.stream();
        float wag = Mth.sin(age * 0.09f) * (0.1f + 0.12f * Math.min(1, limbDistance));
        tail.get(0).yRot += wag + mood.tailYaw(0);
        tail.get(0).xRot += speed * (rightWing != null ? 0.32f : 0.55f) + mood.tailLift();
        for (int i = 1; i < tail.size(); i++) {
            tail.get(i).yRot += Mth.sin(age * 0.09f - i * 0.7f) * 0.1f + mood.tailYaw(i) * 0.6f;
            tail.get(i).xRot += speed * 0.1f + mood.tailLift() * 0.25f;
        }
        if (riding) {
            // Sitting down: the tail lies out along the ground behind instead of hanging through it.
            tail.get(0).xRot = 1.45f;
            for (int i = 1; i < tail.size(); i++) tail.get(i).xRot = 0.03f;
        }
    }

    private void animateEars(float age) {
        if (rightEar == null) return;
        rightEar.resetPose();
        leftEar.resetPose();
        // An occasional flick
        float phase = age % 90f;
        if (phase < 5f) {
            float flick = Mth.sin(phase / 5f * Mth.PI) * 0.35f;
            rightEar.zRot -= flick;
            leftEar.zRot += flick;
        }
    }

    /** Folded on the ground (tucked further back at a run), spread and beating in the air, blending between. */
    private void animateWings(BeastAnimator.Mood mood, float limbDistance, float age) {
        if (rightWing == null) return;
        rightWing.resetPose();
        leftWing.resetPose();
        rightWingTip.resetPose();
        leftWingTip.resetPose();
        float air = mood.air();
        // Beating mostly above the shoulders: on a deep downstroke the two membranes would cross behind the back.
        float flap = (0.3f + Mth.sin(age * (strain == Strain.BAT ? 1.3f : 0.7f)) * 0.45f) * air;
        float breathe = Mth.sin(age * 0.06f) * 0.05f * (1 - air);
        float tuck = Math.min(1, limbDistance) * 0.12f * (1 - air);
        rightWing.yRot = Mth.lerp(air, rightWing.yRot + tuck, 0.15f);
        leftWing.yRot = Mth.lerp(air, leftWing.yRot - tuck, -0.15f);
        rightWing.zRot += flap + breathe; // positive lifts the right wing
        leftWing.zRot -= flap + breathe;
        rightWingTip.yRot = Mth.lerp(air, rightWingTip.yRot, 0.1f + flap * 0.4f);
        leftWingTip.yRot = Mth.lerp(air, leftWingTip.yRot, -0.1f - flap * 0.4f);
    }

    private void animateTentacles(float limbAngle, float limbDistance, float age) {
        for (int i = 0; i < tentacles.size(); i++) {
            ModelPart t = tentacles.get(i);
            t.resetPose();
            float sway = Mth.sin(age * 0.1f + i * 1.3f) * 0.08f + Mth.sin(limbAngle * 0.66f + i) * 0.3f * limbDistance;
            t.xRot += sway;
        }
        for (int i = 0; i < hair.size(); i++) {
            ModelPart h = hair.get(i);
            h.resetPose();
            h.xRot += Mth.sin(age * 0.08f + i) * 0.08f;
        }
    }
}
