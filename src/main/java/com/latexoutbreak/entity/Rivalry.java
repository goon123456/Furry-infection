package com.latexoutbreak.entity;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.ModSounds;
import com.latexoutbreak.block.ModBlocks;
import com.latexoutbreak.infection.Infection;
import com.latexoutbreak.infection.InfectionData;
import com.latexoutbreak.infection.Strain;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * The war between dark and white goo. When one kills the other it absorbs what's left: it heals fully and grows
 * bigger and stronger (up to {@link #MAX_ABSORBED} times), and the loser melts into a puddle of its own goo.
 * A juvenile that wins grows up on the spot. Transformed players of either faction feed on their rivals too.
 */
public final class Rivalry {
    public static final int MAX_ABSORBED = 3;
    private static final ResourceLocation ABSORBED = LatexOutbreak.id("absorbed");
    private static final String TAG = "latexoutbreak:absorbed";

    public static void init() {
        NeoForge.EVENT_BUS.addListener((LivingDeathEvent e) -> {
            if (!(e.getEntity() instanceof LatexBeast victim) || !(e.getEntity().level() instanceof ServerLevel world)) return;
            Entity killer = e.getSource().getEntity();
            if (killer instanceof Mob mob && killer instanceof LatexBeast winner && LatexBeast.rivals(winner.strain(), victim.strain())) {
                absorb(world, mob, winner.strain(), e.getEntity(), victim.strain());
            } else if (killer instanceof ServerPlayer player && Infection.isTransformed(player)) {
                InfectionData data = Infection.get(player);
                if (LatexBeast.rivals(data.strain(), victim.strain())) {
                    player.heal(8);
                    player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
                    player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 400, 0));
                    effects(world, player, e.getEntity(), victim.strain());
                }
            }
        });
    }

    /** How many rivals this beast has absorbed. */
    public static int absorbed(Mob mob) {
        return mob.getPersistentData().getInt(TAG);
    }

    public static void absorb(ServerLevel world, Mob winner, Strain winnerStrain, LivingEntity loser, Strain loserStrain) {
        int count = Math.min(MAX_ABSORBED, absorbed(winner) + 1);
        winner.getPersistentData().putInt(TAG, count);
        modifier(winner, Attributes.MAX_HEALTH, 4.0 * count, AttributeModifier.Operation.ADD_VALUE);
        modifier(winner, Attributes.ATTACK_DAMAGE, 1.0 * count, AttributeModifier.Operation.ADD_VALUE);
        modifier(winner, Attributes.SCALE, 0.08 * count, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        if (winner instanceof AbstractLatexBeast beast) beast.growUp();
        winner.setHealth(winner.getMaxHealth());
        winner.setTarget(null);
        effects(world, winner, loser, loserStrain);
        com.latexoutbreak.anim.BeastActions.play(winner, com.latexoutbreak.anim.BeastAction.ABSORB);
        world.playSound(null, winner.blockPosition(), ModSounds.voice(winnerStrain).call(), SoundSource.HOSTILE, 1.4f, 0.9f);

        // What's left of the loser melts into a puddle.
        BlockPos pos = loser.blockPosition();
        BlockState puddle = ModBlocks.puddleFor(loserStrain).defaultBlockState();
        if (world.getGameRules().getBoolean(LatexOutbreak.DO_GOO_SPREAD) && world.getBlockState(pos).isAir() && puddle.canSurvive(world, pos)) {
            world.setBlockAndUpdate(pos, puddle);
        }
    }

    /** Goo drawn from the loser into the winner. */
    private static void effects(ServerLevel world, LivingEntity winner, LivingEntity loser, Strain loserStrain) {
        Vec3 from = loser.position().add(0, loser.getBbHeight() * 0.5, 0);
        Vec3 to = winner.position().add(0, winner.getBbHeight() * 0.5, 0);
        for (int i = 0; i <= 10; i++) {
            Vec3 p = from.lerp(to, i / 10.0);
            world.sendParticles(Infection.particleFor(loserStrain), p.x, p.y, p.z, 3, 0.1, 0.1, 0.1, 0.01);
        }
        world.playSound(null, winner.blockPosition(), ModSounds.TRANSFORM.get(), SoundSource.HOSTILE, 1f, 0.7f);
    }

    private static void modifier(Mob mob, Holder<Attribute> attribute, double amount, AttributeModifier.Operation op) {
        AttributeInstance instance = mob.getAttribute(attribute);
        if (instance == null) return;
        instance.removeModifier(ABSORBED);
        instance.addPermanentModifier(new AttributeModifier(ABSORBED, amount, op));
    }

    private Rivalry() { }
}
