package com.latexoutbreak.infection;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.ModSounds;
import com.latexoutbreak.network.CallPayload;
import com.latexoutbreak.entity.LatexBeast;
import com.latexoutbreak.entity.ModEntities;
import com.latexoutbreak.network.InfectionSyncPayload;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/** All server-side infection logic: spreading, stages, transformation, cures and syncing. */
public final class Infection {
    public static final AttachmentType<InfectionData> DATA = AttachmentRegistry.<InfectionData>builder()
            .persistent(InfectionData.CODEC)
            .copyOnDeath()
            .initializer(() -> InfectionData.CLEAN)
            .buildAndRegister(LatexOutbreak.id("infection"));

    /** Infection grows by 1% every this many ticks (100 ticks = 5 s, so a fresh hit takes ~8 minutes). */
    private static final int GROWTH_INTERVAL = 100;
    /** Immunity granted by antiserum: 3 minutes. */
    public static final int CURE_IMMUNITY = 20 * 60 * 3;

    private static final List<RegistryEntry<StatusEffect>> STAGE_EFFECTS = List.of(
            StatusEffects.HUNGER, StatusEffects.SLOWNESS, StatusEffects.WEAKNESS, StatusEffects.NAUSEA);

    // ---- queries ------------------------------------------------------------------------------

    public static InfectionData get(PlayerEntity player) {
        return player.getAttachedOrElse(DATA, InfectionData.CLEAN);
    }

    public static boolean isTransformed(PlayerEntity player) {
        return get(player).transformed();
    }

    // ---- changes ------------------------------------------------------------------------------

    public static void set(ServerPlayerEntity player, InfectionData data) {
        player.setAttached(DATA, data);
        sync(player);
    }

    /** Adds infection from a strain. Does nothing to creative players, transformed players or immune players. */
    public static void infect(ServerPlayerEntity player, Strain strain, int amount) {
        if (!player.getServerWorld().getGameRules().getBoolean(LatexOutbreak.DO_LATEX_INFECTION)) return;
        if (player.isCreative() || player.isSpectator()) return;
        InfectionData data = get(player);
        if (data.transformed() || data.immunity() > 0) return;

        if (data.progress() == 0) {
            player.sendMessage(Text.translatable("message.latexoutbreak.infected." + strain.id()).formatted(strain.color()), false);
        }
        int before = data.progress();
        data = data.withStrain(strain).withProgress(before + amount);
        set(player, data);
        stageMessages(player, before, data.progress());
        if (data.progress() >= 100) transform(player, strain);
    }

    /** Fully turns a player into a latex beast of the given strain. */
    public static void transform(ServerPlayerEntity player, Strain strain) {
        set(player, new InfectionData(100, strain, true, 0));
        for (RegistryEntry<StatusEffect> e : STAGE_EFFECTS) player.removeStatusEffect(e);

        ServerWorld world = player.getServerWorld();
        world.playSound(null, player.getBlockPos(), ModSounds.TRANSFORM, SoundCategory.PLAYERS, 1.2f, 1f);
        world.spawnParticles(particleFor(strain), player.getX(), player.getBodyY(0.5), player.getZ(), 60, 0.4, 0.8, 0.4, 0.05);

        player.sendMessage(Text.translatable("message.latexoutbreak.transformed." + strain.id())
                .formatted(strain.color(), Formatting.BOLD), false);
        player.sendMessage(Text.translatable("message.latexoutbreak.transformed.hint").formatted(Formatting.GRAY), false);
    }

    /** Clears infection (and transformation) and grants temporary immunity. */
    public static void cure(ServerPlayerEntity player) {
        InfectionData data = get(player);
        if (data.transformed()) {
            for (RegistryEntry<StatusEffect> e : perksFor(data.strain())) player.removeStatusEffect(e);
        }
        for (RegistryEntry<StatusEffect> e : STAGE_EFFECTS) player.removeStatusEffect(e);
        set(player, InfectionData.CLEAN.withImmunity(CURE_IMMUNITY));
        player.getServerWorld().playSound(null, player.getBlockPos(), ModSounds.CURE, SoundCategory.PLAYERS, 1f, 1f);
    }

    // ---- ticking ------------------------------------------------------------------------------

    /** Winged forms glide instead of falling (hold sneak to drop normally). */
    private static void tickGlide(ServerPlayerEntity player) {
        InfectionData data = get(player);
        if (!data.transformed() || (data.strain() != Strain.DRAGON && data.strain() != Strain.BAT)) return;
        if (!player.isOnGround() && !player.isTouchingWater() && !player.isSneaking() && !player.getAbilities().flying
                && player.getVelocity().y < -0.15) {
            player.addStatusEffect(effect(StatusEffects.SLOW_FALLING, 10, 0));
        }
    }

    private static void tick(MinecraftServer server) {
        int ticks = server.getTicks();
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) tickGlide(player);
        if (ticks % 20 != 0) return;
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            InfectionData data = get(player);
            InfectionData updated = data;
            if (data.immunity() > 0) updated = updated.withImmunity(data.immunity() - 20);

            if (data.transformed()) {
                applyPerks(player, data.strain());
            } else if (data.progress() > 0 && !player.isCreative() && !player.isSpectator()) {
                if (ticks % GROWTH_INTERVAL == 0) {
                    updated = updated.withProgress(data.progress() + 1);
                    stageMessages(player, data.progress(), updated.progress());
                }
                applyStageEffects(player, updated.progress());
            }

            if (!updated.equals(data)) {
                // Immunity alone changing doesn't need a packet; progress changes do.
                if (updated.progress() != data.progress()) set(player, updated);
                else player.setAttached(DATA, updated);
                if (updated.progress() >= 100) transform(player, updated.strain());
            }
        }
    }

    private static void applyStageEffects(ServerPlayerEntity player, int progress) {
        if (progress >= 25) player.addStatusEffect(effect(StatusEffects.HUNGER, 60, 0));
        if (progress >= 50) player.addStatusEffect(effect(StatusEffects.SLOWNESS, 60, 0));
        if (progress >= 75) player.addStatusEffect(effect(StatusEffects.WEAKNESS, 60, 0));
        if (progress >= 60 && player.getRandom().nextInt(25) == 0) {
            player.addStatusEffect(effect(StatusEffects.NAUSEA, 120, 0));
            player.sendMessage(Text.translatable("message.latexoutbreak.itch").formatted(Formatting.DARK_GRAY, Formatting.ITALIC), true);
        }
        if (player.getRandom().nextInt(4) == 0) {
            player.getServerWorld().spawnParticles(particleFor(get(player).strain()),
                    player.getX(), player.getBodyY(0.6), player.getZ(), 1 + progress / 30, 0.25, 0.4, 0.25, 0.01);
        }
    }

    private static void stageMessages(ServerPlayerEntity player, int before, int after) {
        boolean crossed = false;
        for (int stage : new int[]{25, 50, 75, 90}) {
            if (before < stage && after >= stage) {
                player.sendMessage(Text.translatable("message.latexoutbreak.stage." + stage).formatted(Formatting.GOLD), false);
                crossed = true;
            }
        }
        if (crossed) player.playSoundToPlayer(ModSounds.CREEP, SoundCategory.PLAYERS, 0.8f, 1f);
    }

    private static List<RegistryEntry<StatusEffect>> perksFor(Strain strain) {
        return switch (strain) {
            case DARK -> List.of(StatusEffects.NIGHT_VISION, StatusEffects.STRENGTH, StatusEffects.SPEED);
            case WHITE -> List.of(StatusEffects.NIGHT_VISION, StatusEffects.SPEED, StatusEffects.JUMP_BOOST);
            case SHARK -> List.of(StatusEffects.NIGHT_VISION, StatusEffects.WATER_BREATHING, StatusEffects.DOLPHINS_GRACE);
            case FOX -> List.of(StatusEffects.NIGHT_VISION, StatusEffects.SPEED);
            case TIGER -> List.of(StatusEffects.NIGHT_VISION, StatusEffects.STRENGTH, StatusEffects.RESISTANCE);
            case DRAGON -> List.of(StatusEffects.NIGHT_VISION, StatusEffects.FIRE_RESISTANCE, StatusEffects.SLOW_FALLING);
            case BAT -> List.of(StatusEffects.NIGHT_VISION, StatusEffects.SPEED, StatusEffects.SLOW_FALLING);
            case SNAKE -> List.of(StatusEffects.NIGHT_VISION, StatusEffects.SPEED);
            case SQUID -> List.of(StatusEffects.NIGHT_VISION, StatusEffects.WATER_BREATHING, StatusEffects.CONDUIT_POWER);
            case DEER -> List.of(StatusEffects.NIGHT_VISION, StatusEffects.SPEED, StatusEffects.JUMP_BOOST);
            case NONE -> List.of();
        };
    }

    private static void applyPerks(ServerPlayerEntity player, Strain strain) {
        // Night vision is kept above 10 s so the screen doesn't flicker as it runs out.
        player.addStatusEffect(effect(StatusEffects.NIGHT_VISION, 260, 0));
        switch (strain) {
            case DARK -> {
                player.addStatusEffect(effect(StatusEffects.STRENGTH, 60, 0));
                player.addStatusEffect(effect(StatusEffects.SPEED, 60, 0));
            }
            case WHITE -> {
                player.addStatusEffect(effect(StatusEffects.SPEED, 60, 1));
                player.addStatusEffect(effect(StatusEffects.JUMP_BOOST, 60, 1));
            }
            case SHARK -> {
                player.addStatusEffect(effect(StatusEffects.WATER_BREATHING, 60, 0));
                if (player.isTouchingWater()) player.addStatusEffect(effect(StatusEffects.DOLPHINS_GRACE, 60, 0));
            }
            case FOX -> player.addStatusEffect(effect(StatusEffects.SPEED, 60, 0)); // + no fall damage, see init()
            case TIGER -> {
                player.addStatusEffect(effect(StatusEffects.STRENGTH, 60, 1));
                player.addStatusEffect(effect(StatusEffects.RESISTANCE, 60, 0));
            }
            case DRAGON -> player.addStatusEffect(effect(StatusEffects.FIRE_RESISTANCE, 60, 0)); // + gliding, see tickGlide()
            case BAT -> player.addStatusEffect(effect(StatusEffects.SPEED, 60, 0));             // + gliding
            case SNAKE -> {
                player.addStatusEffect(effect(StatusEffects.SPEED, 60, 0));
                player.removeStatusEffect(StatusEffects.POISON); // venom-proof
            }
            case SQUID -> {
                player.addStatusEffect(effect(StatusEffects.WATER_BREATHING, 60, 0));
                if (player.isTouchingWater()) player.addStatusEffect(effect(StatusEffects.CONDUIT_POWER, 60, 0));
            }
            case DEER -> {
                player.addStatusEffect(effect(StatusEffects.SPEED, 60, 1));
                player.addStatusEffect(effect(StatusEffects.JUMP_BOOST, 60, 0));
            }
            case NONE -> { }
        }
    }

    private static StatusEffectInstance effect(RegistryEntry<StatusEffect> type, int duration, int amplifier) {
        return new StatusEffectInstance(type, duration, amplifier, true, false, true);
    }

    public static ParticleEffect particleFor(Strain strain) {
        return switch (strain) {
            case WHITE, DEER -> ParticleTypes.WHITE_ASH;
            case SHARK, SQUID -> ParticleTypes.BUBBLE_POP;
            case FOX, TIGER -> ParticleTypes.SMALL_FLAME;
            case DRAGON, SNAKE -> ParticleTypes.HAPPY_VILLAGER;
            default -> ParticleTypes.SQUID_INK;
        };
    }

    public static EntityType<? extends MobEntity> beastFor(Strain strain) {
        return switch (strain) {
            case WHITE -> ModEntities.WHITE_GOO_CAT;
            case SHARK -> ModEntities.GOO_SHARK;
            case FOX -> ModEntities.GOO_FOX;
            case TIGER -> ModEntities.GOO_TIGER;
            case DRAGON -> ModEntities.GOO_DRAGON;
            case BAT -> ModEntities.GOO_BAT;
            case SNAKE -> ModEntities.GOO_SNAKE;
            case SQUID -> ModEntities.GOO_SQUID;
            case DEER -> ModEntities.GOO_DEER;
            case DARK, NONE -> ModEntities.DARK_GOO_WOLF;
        };
    }

    /** Which strain (if any) the killer of something spreads. */
    private static Strain strainOf(Entity attacker) {
        if (attacker instanceof LatexBeast beast) return beast.strain();
        if (attacker instanceof PlayerEntity player && isTransformed(player)) return get(player).strain();
        return Strain.NONE;
    }

    // ---- syncing ------------------------------------------------------------------------------

    private static InfectionSyncPayload payload(ServerPlayerEntity player) {
        InfectionData d = get(player);
        return new InfectionSyncPayload(player.getId(), d.strain().ordinal(), d.transformed(), d.progress());
    }

    /** Sends a player's state to themselves and everyone who can see them. */
    public static void sync(ServerPlayerEntity player) {
        InfectionSyncPayload payload = payload(player);
        if (ServerPlayNetworking.canSend(player, InfectionSyncPayload.ID)) ServerPlayNetworking.send(player, payload);
        for (ServerPlayerEntity other : PlayerLookup.tracking(player)) {
            if (other != player && ServerPlayNetworking.canSend(other, InfectionSyncPayload.ID)) ServerPlayNetworking.send(other, payload);
        }
    }

    // ---- events -------------------------------------------------------------------------------


    /**
     * How the client answers {@link #beastStrain} for players, since the attachment only lives on the server.
     * Set by the client initializer.
     */
    public static Function<PlayerEntity, Strain> clientLookup = p -> null;

    /** The beast strain a player is transformed into, or null. Works on either side. */
    public static Strain beastStrain(PlayerEntity player) {
        if (player.getWorld().isClient()) return clientLookup.apply(player);
        InfectionData data = get(player);
        return data.transformed() ? data.strain() : null;
    }

    private static final int CALL_COOLDOWN = 60;
    private static final Map<UUID, Long> LAST_CALL = new HashMap<>();

    /** A transformed player pressed the call key: howl, hiss or roar so everyone nearby hears it. */
    private static void call(ServerPlayerEntity player) {
        Strain strain = beastStrain(player);
        if (strain == null || player.isSpectator() || !player.isAlive()) return;
        long now = player.getServerWorld().getTime();
        Long last = LAST_CALL.get(player.getUuid());
        if (last != null && now - last < CALL_COOLDOWN && now >= last) return;
        LAST_CALL.put(player.getUuid(), now);
        player.getServerWorld().playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.voice(strain).call(), SoundCategory.PLAYERS, 2.0f, 0.95f + player.getRandom().nextFloat() * 0.1f);
        player.getServerWorld().spawnParticles(particleFor(strain), player.getX(), player.getEyeY(), player.getZ(), 8, 0.3, 0.2, 0.3, 0.02);
    }

    public static void init() {
        ServerPlayNetworking.registerGlobalReceiver(CallPayload.ID, (payload, context) -> call(context.player()));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> LAST_CALL.remove(handler.player.getUuid()));
        ServerTickEvents.END_SERVER_TICK.register(Infection::tick);

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> sync(handler.getPlayer()));
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> sync(player));
        EntityTrackingEvents.START_TRACKING.register((tracked, viewer) -> {
            if (tracked instanceof ServerPlayerEntity trackedPlayer && ServerPlayNetworking.canSend(viewer, InfectionSyncPayload.ID)) {
                ServerPlayNetworking.send(viewer, payload(trackedPlayer));
            }
        });

        // Dying clears an unfinished infection. A full transformation stays.
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            InfectionData data = get(newPlayer);
            if (!data.transformed() && data.progress() > 0) newPlayer.setAttached(DATA, InfectionData.CLEAN);
            sync(newPlayer);
        });

        // Fox forms always land on their feet.
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
                !(entity instanceof ServerPlayerEntity p && source.isIn(DamageTypeTags.IS_FALL)
                        && isTransformed(p) && get(p).strain() == Strain.FOX));

        // Transformed players spread their strain with their attacks.
        AttackEntityCallback.EVENT.register((player, world, hand, target, hit) -> {
            if (!world.isClient && target instanceof ServerPlayerEntity victim && isTransformed(player)
                    && player.getAttackCooldownProgress(0.5f) > 0.9f) {
                infect(victim, get(player).strain(), 10);
            }
            return ActionResult.PASS;
        });

        // Villagers killed by a latex beast (or a transformed player) become beasts themselves.
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
            if (!(entity instanceof VillagerEntity villager)) return true;
            if (!villager.getWorld().getGameRules().getBoolean(LatexOutbreak.DO_LATEX_INFECTION)) return true;
            Strain strain = strainOf(source.getAttacker());
            if (strain == Strain.NONE) return true;
            MobEntity beast = villager.convertTo(beastFor(strain), false);
            if (beast == null) return true;
            beast.setHealth(beast.getMaxHealth());
            if (villager.getWorld() instanceof ServerWorld world) {
                world.playSound(null, beast.getBlockPos(), ModSounds.TRANSFORM, SoundCategory.HOSTILE, 1f, 1.1f);
                world.spawnParticles(particleFor(strain), beast.getX(), beast.getBodyY(0.5), beast.getZ(), 40, 0.3, 0.6, 0.3, 0.05);
            }
            return false;
        });
    }

    private Infection() { }
}
