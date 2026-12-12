package com.latexoutbreak.client.model;

import com.latexoutbreak.infection.Strain;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.AnimationUtils;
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
    private final boolean digitigrade;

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
    }

    private static ModelPart optional(ModelPart parent, String name) {
        return parent.hasChild(name) ? parent.getChild(name) : null;
    }

    @Override
    public void setupAnim(T entity, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
        super.setupAnim(entity, limbAngle, limbDistance, age, headYaw, headPitch);

        // Hunting mobs reach forward with their claws, like they're about to grab you.
        if (entity instanceof Mob mob && !(entity instanceof Player) && mob.isAggressive()) {
            AnimationUtils.swingWeaponDown(leftArm, rightArm, mob, attackTime, age);
        }

        if (digitigrade && !riding) {
            // Thighs tilt forward, shins back: the bent "animal leg" stance.
            rightLeg.xRot -= 0.4f;
            leftLeg.xRot -= 0.4f;
            rightLeg.y -= 0.3f;
            leftLeg.y -= 0.3f;
        }

        animateTail(limbAngle, limbDistance, age);
        animateEars(age);
        animateWings(entity, age);
        animateTentacles(limbAngle, limbDistance, age);
    }

    private void animateTail(float limbAngle, float limbDistance, float age) {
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
        float wag = Mth.sin(age * 0.15f) * (0.12f + limbDistance * 0.3f);
        tail.get(0).yRot += wag;
        tail.get(0).xRot += limbDistance * 0.35f; // tail lifts when running
        for (int i = 1; i < tail.size(); i++) {
            tail.get(i).yRot += Mth.sin(age * 0.15f - i * 0.6f) * 0.12f;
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

    private void animateWings(T entity, float age) {
        if (rightWing == null) return;
        rightWing.resetPose();
        leftWing.resetPose();
        rightWingTip.resetPose();
        leftWingTip.resetPose();
        boolean airborne = !entity.onGround() && !entity.isInWater();
        if (airborne) {
            float flap = Mth.sin(age * (strain == Strain.BAT ? 1.3f : 0.7f)) * 0.7f;
            rightWing.yRot = 0.15f;
            leftWing.yRot = -0.15f;
            rightWing.zRot = flap;
            leftWing.zRot = -flap;
            rightWingTip.yRot = 0.1f + flap * 0.4f;
            leftWingTip.yRot = -0.1f - flap * 0.4f;
        } else {
            float breathe = Mth.sin(age * 0.06f) * 0.05f;
            rightWing.zRot += breathe;
            leftWing.zRot -= breathe;
        }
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
