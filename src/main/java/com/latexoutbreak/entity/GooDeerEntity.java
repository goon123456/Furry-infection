package com.latexoutbreak.entity;

import com.latexoutbreak.infection.Strain;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** A skittish antlered goo deer. Runs from you, but charges if you get too close. */
public class GooDeerEntity extends AbstractLatexBeast {
    public GooDeerEntity(EntityType<? extends Monster> type, Level world) { super(type, world); }

    public static AttributeSupplier.Builder createAttributes() {
        return beastAttributes(24, 5, 0.3).add(Attributes.ATTACK_KNOCKBACK, 1.5);
    }

    @Override public Strain strain() { return Strain.DEER; }

    @Override
    protected void initAttackGoals() {
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.35, false));
        this.goalSelector.addGoal(3, new AvoidEntityGoal<>(this, Player.class, 12.0f, 1.0, 1.4,
                p -> this.getTarget() == null && LatexBeast.isEnemy(this, p)));
    }

    @Override
    protected void initTargets() {
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 5, true, false,
                p -> LatexBeast.isEnemy(this, p) && this.distanceToSqr(p) < 16));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        LivingEntity target = getTarget();
        // Lose interest once you back off, unless you hurt it.
        if (target != null && target != getLastHurtByMob() && distanceToSqr(target) > 100) setTarget(null);
    }

}
