package com.latexoutbreak;

import com.latexoutbreak.entity.LatexBeast;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;

/** Applies the config's spawn rate and creature strength. */
final class Balance {
    private static final ResourceLocation HEALTH = LatexOutbreak.id("config_health");
    private static final ResourceLocation DAMAGE = LatexOutbreak.id("config_damage");

    static void init() {
        GunCompat.init();
        NeoForge.EVENT_BUS.addListener((MobSpawnEvent.PositionCheck e) -> {
            if (!(e.getEntity() instanceof LatexBeast)) return;
            MobSpawnType type = e.getSpawnType();
            if (type != MobSpawnType.NATURAL && type != MobSpawnType.CHUNK_GENERATION) return;
            double rate = LatexConfig.SPAWN_RATE.get();
            if (rate < 1.0 && e.getEntity().getRandom().nextDouble() >= rate) e.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
        });

        // Re-applied every time a creature joins a world, so config changes reach existing creatures too.
        NeoForge.EVENT_BUS.addListener((EntityJoinLevelEvent e) -> {
            if (e.getLevel().isClientSide() || !(e.getEntity() instanceof LivingEntity living) || !(living instanceof LatexBeast)) return;
            float ratio = living.getMaxHealth() > 0 ? living.getHealth() / living.getMaxHealth() : 1f;
            GunCompat.applyHealth(living);
            multiply(living, Attributes.MAX_HEALTH, HEALTH, LatexConfig.CREATURE_HEALTH.get());
            multiply(living, Attributes.ATTACK_DAMAGE, DAMAGE, LatexConfig.CREATURE_DAMAGE.get());
            living.setHealth(Math.max(1f, ratio * living.getMaxHealth()));
        });
    }

    private static void multiply(LivingEntity living, Holder<Attribute> attribute, ResourceLocation id, double factor) {
        AttributeInstance instance = living.getAttribute(attribute);
        if (instance == null) return;
        instance.removeModifier(id);
        if (factor != 1.0) instance.addPermanentModifier(new AttributeModifier(id, factor - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    private Balance() { }
}
