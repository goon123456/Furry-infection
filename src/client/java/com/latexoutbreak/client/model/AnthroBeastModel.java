package com.latexoutbreak.client.model;

import com.latexoutbreak.infection.Strain;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.CrossbowPosing;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * One humanoid-animal rig shared by every latex creature and by transformed players. The geometry comes from
 * {@link BeastModels} (generated); this class finds the optional parts (tails, ears, wings, tentacles, digitigrade
 * legs) by name and animates them on top of the normal biped animation.
 */
public class AnthroBeastModel<T extends LivingEntity> extends BipedEntityModel<T> {
    private final Strain strain;
    private final List<ModelPart> tail = new ArrayList<>();
    private final List<ModelPart> tentacles = new ArrayList<>();
    private final List<ModelPart> hair = new ArrayList<>();
    private final ModelPart rightEar, leftEar, rightWing, leftWing, rightWingTip, leftWingTip;
    private final boolean digitigrade;

    public AnthroBeastModel(ModelPart root, Strain strain) {
        super(root, RenderLayer::getEntityCutoutNoCull);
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
    public void setAngles(T entity, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
        super.setAngles(entity, limbAngle, limbDistance, age, headYaw, headPitch);

        // Hunting mobs reach forward with their claws, like they're about to grab you.
        if (entity instanceof MobEntity mob && !(entity instanceof PlayerEntity) && mob.isAttacking()) {
            CrossbowPosing.meleeAttack(leftArm, rightArm, mob, handSwingProgress, age);
        }

        if (digitigrade && !riding) {
            // Thighs tilt forward, shins back: the bent "animal leg" stance.
            rightLeg.pitch -= 0.4f;
            leftLeg.pitch -= 0.4f;
            rightLeg.pivotY -= 0.3f;
            leftLeg.pivotY -= 0.3f;
        }

        animateTail(limbAngle, limbDistance, age);
        animateEars(age);
        animateWings(entity, age);
        animateTentacles(limbAngle, limbDistance, age);
    }

    private void animateTail(float limbAngle, float limbDistance, float age) {
        for (ModelPart t : tail) t.resetTransform();
        if (tail.isEmpty()) return;
        if (strain == Strain.SNAKE) {
            // Slither: a wave travels down the body. The first ground segment swings with yaw,
            // the rest lie flat, so for them a sideways swing is a roll.
            float speed = 0.25f + limbDistance;
            for (int i = 1; i < tail.size(); i++) {
                float wave = MathHelper.sin(limbAngle * 0.6f + age * 0.08f - i * 0.9f) * 0.35f * speed;
                if (i == 1) tail.get(i).yaw += wave;
                else tail.get(i).roll += wave;
            }
            return;
        }
        float wag = MathHelper.sin(age * 0.15f) * (0.12f + limbDistance * 0.3f);
        tail.get(0).yaw += wag;
        tail.get(0).pitch += limbDistance * 0.35f; // tail lifts when running
        for (int i = 1; i < tail.size(); i++) {
            tail.get(i).yaw += MathHelper.sin(age * 0.15f - i * 0.6f) * 0.12f;
        }
    }

    private void animateEars(float age) {
        if (rightEar == null) return;
        rightEar.resetTransform();
        leftEar.resetTransform();
        // An occasional flick
        float phase = age % 90f;
        if (phase < 5f) {
            float flick = MathHelper.sin(phase / 5f * MathHelper.PI) * 0.35f;
            rightEar.roll -= flick;
            leftEar.roll += flick;
        }
    }

    private void animateWings(T entity, float age) {
        if (rightWing == null) return;
        rightWing.resetTransform();
        leftWing.resetTransform();
        rightWingTip.resetTransform();
        leftWingTip.resetTransform();
        boolean airborne = !entity.isOnGround() && !entity.isTouchingWater();
        if (airborne) {
            float flap = MathHelper.sin(age * (strain == Strain.BAT ? 1.3f : 0.7f)) * 0.7f;
            rightWing.yaw = 0.15f;
            leftWing.yaw = -0.15f;
            rightWing.roll = flap;
            leftWing.roll = -flap;
            rightWingTip.yaw = 0.1f + flap * 0.4f;
            leftWingTip.yaw = -0.1f - flap * 0.4f;
        } else {
            float breathe = MathHelper.sin(age * 0.06f) * 0.05f;
            rightWing.roll += breathe;
            leftWing.roll -= breathe;
        }
    }

    private void animateTentacles(float limbAngle, float limbDistance, float age) {
        for (int i = 0; i < tentacles.size(); i++) {
            ModelPart t = tentacles.get(i);
            t.resetTransform();
            float sway = MathHelper.sin(age * 0.1f + i * 1.3f) * 0.08f + MathHelper.sin(limbAngle * 0.66f + i) * 0.3f * limbDistance;
            t.pitch += sway;
        }
        for (int i = 0; i < hair.size(); i++) {
            ModelPart h = hair.get(i);
            h.resetTransform();
            h.pitch += MathHelper.sin(age * 0.08f + i) * 0.08f;
        }
    }
}
