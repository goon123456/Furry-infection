package com.latexoutbreak.lab;

import com.latexoutbreak.LatexOutbreak;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Out cold from trap darts: can't move, jump, fight or use anything until it wears off. */
public class KnockedOutEffect extends MobEffect {
    public KnockedOutEffect() {
        super(MobEffectCategory.HARMFUL, 0x5ad6ec);
        addAttributeModifier(Attributes.MOVEMENT_SPEED, LatexOutbreak.id("knocked_out_speed"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        addAttributeModifier(Attributes.JUMP_STRENGTH, LatexOutbreak.id("knocked_out_jump"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        addAttributeModifier(Attributes.FLYING_SPEED, LatexOutbreak.id("knocked_out_fly"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity instanceof Mob mob) Capture.pacify(mob);
        return true;
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return true;
    }
}
