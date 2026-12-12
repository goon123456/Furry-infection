package com.latexoutbreak.infection;

import com.latexoutbreak.LatexOutbreak;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import java.util.function.Supplier;
import com.latexoutbreak.ModSounds;
import com.latexoutbreak.network.CallPayload;
import com.latexoutbreak.entity.LatexBeast;
import com.latexoutbreak.entity.ModEntities;
import com.latexoutbreak.network.InfectionSyncPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/** All server-side infection logic: spreading, stages, transformation, cures and syncing. */
public final class Infection {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, LatexOutbreak.MOD_ID);
    public static final Supplier<AttachmentType<InfectionData>> DATA = ATTACHMENTS.register("infection",
            () -> AttachmentType.builder(() -> InfectionData.CLEAN).serialize(InfectionData.CODEC).copyOnDeath().build());

    /** Infection grows by 1% every this many ticks (config: 5 s by default, so a fresh hit takes ~8 minutes). */
    private static int growthInterval() {
        return 20 * com.latexoutbreak.LatexConfig.GROWTH_SECONDS.get();
    }

    /** Immunity granted by antiserum and strain cures (config: 3 minutes by default). */
    public static int cureImmunity() {
        return 20 * com.latexoutbreak.LatexConfig.CURE_IMMUNITY_SECONDS.get();
    }

    private static final List<Holder<MobEffect>> STAGE_EFFECTS = List.of(
            MobEffects.HUNGER, MobEffects.MOVEMENT_SLOWDOWN, MobEffects.WEAKNESS, MobEffects.CONFUSION);

    // ---- queries ------------------------------------------------------------------------------

    public static InfectionData get(Player player) {
        return player.getData(DATA);
    }

    public static boolean isTransformed(Player player) {
        return get(player).transformed();
    }

    // ---- changes ------------------------------------------------------------------------------

    public static void set(ServerPlayer player, InfectionData data) {
        player.setData(DATA, data);
        sync(player);
    }

    /** How the goo got in. Contact can be blocked by a hazmat suit and is scaled by the config; injections can't. */
    public enum Source { HIT, PUDDLE, INJECTION, GAS }

    /** Goo from a hit (creature, spit or transformed player). */
    public static void infect(ServerPlayer player, Strain strain, int amount) {
        infect(player, strain, amount, Source.HIT);
    }

    /** Adds infection from a strain. Does nothing to creative players, transformed players or immune players. */
    public static void infect(ServerPlayer player, Strain strain, int amount, Source source) {
        if (!player.serverLevel().getGameRules().getBoolean(LatexOutbreak.DO_LATEX_INFECTION)) return;
        if (player.isCreative() || player.isSpectator()) return;
        InfectionData data = get(player);
        if (data.transformed() || data.immunity() > 0) return;
        if (source != Source.INJECTION) {
            if (source == Source.PUDDLE && player.hasEffect(com.latexoutbreak.facility.FacilityRegistry.DECONTAMINATED)) return;
            amount = com.latexoutbreak.LatexConfig.scaleInfection(amount);
            // gas is breathed in: only a filter helps (checked by the gas cloud), not the suit's fabric
            if (source != Source.GAS) amount = com.latexoutbreak.research.Hazmat.reduce(player, amount, source == Source.PUDDLE);
            if (amount <= 0) return;
        }

        if (data.progress() == 0 || data.strain() == Strain.NONE) {
            player.displayClientMessage(Component.translatable("message.latexoutbreak.infected." + strain.id()).withStyle(strain.color()), false);
            data = data.withStrain(strain).withHybrid(Strain.NONE);
        } else if (data.strain() != strain && data.hybrid() != strain) {
            // A second strain gets into blood that's already fighting the first: the two fuse.
            // The first strain stays dominant; the newest one replaces any earlier mix.
            data = data.withHybrid(strain);
            player.displayClientMessage(Component.translatable("message.latexoutbreak.fusing",
                    strainName(data.strain()), strainName(strain)).withStyle(ChatFormatting.LIGHT_PURPLE), false);
            player.serverLevel().playSound(null, player.blockPosition(), ModSounds.CREEP.get(), SoundSource.PLAYERS, 1f, 0.7f);
        }
        int before = data.progress();
        data = data.withProgress(before + amount);
        set(player, data);
        stageMessages(player, before, data.progress());
        if (data.progress() >= 100) transform(player, data.strain(), data.hybrid());
    }

    public static Component strainName(Strain strain) {
        return Component.translatable("strain.latexoutbreak." + strain.id());
    }

    /** The name of a player's form, e.g. "Dark Latex" or "Dark Latex / Goo Fox hybrid". */
    public static Component formName(Strain strain, Strain hybrid) {
        if (hybrid == Strain.NONE || hybrid == strain) return strainName(strain);
        return Component.translatable("strain.latexoutbreak.hybrid", strainName(strain), strainName(hybrid));
    }

    /** Fully turns a player into a latex beast of the given strain. */
    public static void transform(ServerPlayer player, Strain strain) {
        transform(player, strain, Strain.NONE);
    }

    /** Fully turns a player into a latex beast: a hybrid of two strains if hybrid isn't NONE. */
    public static void transform(ServerPlayer player, Strain strain, Strain hybrid) {
        InfectionData old = get(player);
        if (old.transformed()) removePerks(player, old);
        if (hybrid == strain) hybrid = Strain.NONE;
        set(player, new InfectionData(100, strain, true, 0, hybrid));
        for (Holder<MobEffect> e : STAGE_EFFECTS) player.removeEffect(e);

        ServerLevel world = player.serverLevel();
        com.latexoutbreak.anim.BeastActions.play(player, com.latexoutbreak.anim.BeastAction.TRANSFORM);
        world.playSound(null, player.blockPosition(), ModSounds.TRANSFORM.get(), SoundSource.PLAYERS, 1.2f, 1f);
        world.sendParticles(particleFor(strain), player.getX(), player.getY(0.5), player.getZ(), 60, 0.4, 0.8, 0.4, 0.05);

        if (hybrid != Strain.NONE) {
            world.sendParticles(particleFor(hybrid), player.getX(), player.getY(0.5), player.getZ(), 40, 0.4, 0.8, 0.4, 0.05);
            player.displayClientMessage(Component.translatable("message.latexoutbreak.transformed.hybrid",
                    strainName(strain), strainName(hybrid)).withStyle(strain.color(), ChatFormatting.BOLD), false);
        } else {
            player.displayClientMessage(Component.translatable("message.latexoutbreak.transformed." + strain.id())
                    .withStyle(strain.color(), ChatFormatting.BOLD), false);
        }
        player.displayClientMessage(Component.translatable("message.latexoutbreak.transformed.hint").withStyle(ChatFormatting.GRAY), false);
    }

    /**
     * A full dose of serum straight into the blood (syringe or cryo pod): transforms the player, or, if they're
     * already a beast of another strain, fuses the new strain into them as a hybrid.
     */
    public static void injectSerum(ServerPlayer player, Strain strain) {
        InfectionData data = get(player);
        if (data.transformed() && data.strain() != strain) transform(player, data.strain(), strain);
        else transform(player, strain);
    }

    /** Clears infection (and transformation) and grants temporary immunity. */
    public static void cure(ServerPlayer player) {
        InfectionData data = get(player);
        if (data.transformed()) removePerks(player, data);
        for (Holder<MobEffect> e : STAGE_EFFECTS) player.removeEffect(e);
        set(player, InfectionData.CLEAN.withImmunity(cureImmunity()));
        player.serverLevel().playSound(null, player.blockPosition(), ModSounds.CURE.get(), SoundSource.PLAYERS, 1f, 1f);
    }

    private static void removePerks(ServerPlayer player, InfectionData data) {
        for (Holder<MobEffect> e : perksFor(data.strain())) player.removeEffect(e);
        for (Holder<MobEffect> e : perksFor(data.hybrid())) player.removeEffect(e);
    }

    // ---- ticking ------------------------------------------------------------------------------

    /** Winged forms glide instead of falling (hold sneak to drop normally). */
    private static void tickGlide(ServerPlayer player) {
        InfectionData data = get(player);
        if (!data.transformed() || (!data.has(Strain.DRAGON) && !data.has(Strain.BAT))) return;
        if (!player.onGround() && !player.isInWater() && !player.isShiftKeyDown() && !player.getAbilities().flying
                && player.getDeltaMovement().y < -0.15) {
            player.addEffect(effect(MobEffects.SLOW_FALLING, 10, 0));
        }
    }

    private static void tick(MinecraftServer server) {
        int ticks = server.getTickCount();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) tickGlide(player);
        if (ticks % 20 != 0) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            InfectionData data = get(player);
            InfectionData updated = data;
            if (data.immunity() > 0) updated = updated.withImmunity(data.immunity() - 20);

            if (data.transformed()) {
                applyPerks(player, data.strain());
                if (data.isHybrid()) applyPerks(player, data.hybrid());
            } else if (data.progress() > 0 && !player.isCreative() && !player.isSpectator()) {
                boolean decon = player.hasEffect(com.latexoutbreak.facility.FacilityRegistry.DECONTAMINATED);
                if (!decon && ticks % growthInterval() == 0) {
                    updated = updated.withProgress(data.progress() + 1);
                    stageMessages(player, data.progress(), updated.progress());
                }
                applyStageEffects(player, updated.progress());
            }

            if (!updated.equals(data)) {
                // Immunity alone changing doesn't need a packet; progress changes do.
                if (updated.progress() != data.progress()) set(player, updated);
                else player.setData(DATA, updated);
                if (updated.progress() >= 100) transform(player, updated.strain(), updated.hybrid());
            }
        }
    }

    private static void applyStageEffects(ServerPlayer player, int progress) {
        if (progress >= 25) player.addEffect(effect(MobEffects.HUNGER, 60, 0));
        if (progress >= 50) player.addEffect(effect(MobEffects.MOVEMENT_SLOWDOWN, 60, 0));
        if (progress >= 75) player.addEffect(effect(MobEffects.WEAKNESS, 60, 0));
        if (progress >= 60 && player.getRandom().nextInt(25) == 0) {
            player.addEffect(effect(MobEffects.CONFUSION, 120, 0));
            player.displayClientMessage(Component.translatable("message.latexoutbreak.itch").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC), true);
        }
        if (player.getRandom().nextInt(4) == 0) {
            player.serverLevel().sendParticles(particleFor(get(player).strain()),
                    player.getX(), player.getY(0.6), player.getZ(), 1 + progress / 30, 0.25, 0.4, 0.25, 0.01);
        }
    }

    private static void stageMessages(ServerPlayer player, int before, int after) {
        boolean crossed = false;
        for (int stage : new int[]{25, 50, 75, 90}) {
            if (before < stage && after >= stage) {
                player.displayClientMessage(Component.translatable("message.latexoutbreak.stage." + stage).withStyle(ChatFormatting.GOLD), false);
                crossed = true;
            }
        }
        if (crossed) player.playNotifySound(ModSounds.CREEP.get(), SoundSource.PLAYERS, 0.8f, 1f);
    }

    private static List<Holder<MobEffect>> perksFor(Strain strain) {
        return switch (strain) {
            case DARK -> List.of(MobEffects.NIGHT_VISION, MobEffects.DAMAGE_BOOST, MobEffects.MOVEMENT_SPEED);
            case WHITE -> List.of(MobEffects.NIGHT_VISION, MobEffects.MOVEMENT_SPEED, MobEffects.JUMP);
            case SHARK -> List.of(MobEffects.NIGHT_VISION, MobEffects.WATER_BREATHING, MobEffects.DOLPHINS_GRACE);
            case FOX -> List.of(MobEffects.NIGHT_VISION, MobEffects.MOVEMENT_SPEED);
            case TIGER -> List.of(MobEffects.NIGHT_VISION, MobEffects.DAMAGE_BOOST, MobEffects.DAMAGE_RESISTANCE);
            case DRAGON -> List.of(MobEffects.NIGHT_VISION, MobEffects.FIRE_RESISTANCE, MobEffects.SLOW_FALLING);
            case BAT -> List.of(MobEffects.NIGHT_VISION, MobEffects.MOVEMENT_SPEED, MobEffects.SLOW_FALLING);
            case SNAKE -> List.of(MobEffects.NIGHT_VISION, MobEffects.MOVEMENT_SPEED);
            case SQUID -> List.of(MobEffects.NIGHT_VISION, MobEffects.WATER_BREATHING, MobEffects.CONDUIT_POWER);
            case DEER -> List.of(MobEffects.NIGHT_VISION, MobEffects.MOVEMENT_SPEED, MobEffects.JUMP);
            case NONE -> List.of();
        };
    }

    private static void applyPerks(ServerPlayer player, Strain strain) {
        // Night vision is kept above 10 s so the screen doesn't flicker as it runs out.
        player.addEffect(effect(MobEffects.NIGHT_VISION, 260, 0));
        switch (strain) {
            case DARK -> {
                player.addEffect(effect(MobEffects.DAMAGE_BOOST, 60, 0));
                player.addEffect(effect(MobEffects.MOVEMENT_SPEED, 60, 0));
            }
            case WHITE -> {
                player.addEffect(effect(MobEffects.MOVEMENT_SPEED, 60, 1));
                player.addEffect(effect(MobEffects.JUMP, 60, 1));
            }
            case SHARK -> {
                player.addEffect(effect(MobEffects.WATER_BREATHING, 60, 0));
                if (player.isInWater()) player.addEffect(effect(MobEffects.DOLPHINS_GRACE, 60, 0));
            }
            case FOX -> player.addEffect(effect(MobEffects.MOVEMENT_SPEED, 60, 0)); // + no fall damage, see init()
            case TIGER -> { // + sprint burst, see StrainAbilities
                player.addEffect(effect(MobEffects.DAMAGE_BOOST, 60, 1));
                player.addEffect(effect(MobEffects.DAMAGE_RESISTANCE, 60, 0));
            }
            case DRAGON -> player.addEffect(effect(MobEffects.FIRE_RESISTANCE, 60, 0)); // + gliding, see tickGlide()
            case BAT -> player.addEffect(effect(MobEffects.MOVEMENT_SPEED, 60, 0));             // + gliding
            case SNAKE -> {
                player.addEffect(effect(MobEffects.MOVEMENT_SPEED, 60, 0));
                player.removeEffect(MobEffects.POISON); // venom-proof
            }
            case SQUID -> {
                player.addEffect(effect(MobEffects.WATER_BREATHING, 60, 0));
                if (player.isInWater()) player.addEffect(effect(MobEffects.CONDUIT_POWER, 60, 0));
            }
            case DEER -> player.addEffect(effect(MobEffects.MOVEMENT_SPEED, 60, 1)); // + high jumps, see StrainAbilities
            case NONE -> { }
        }
    }

    private static MobEffectInstance effect(Holder<MobEffect> type, int duration, int amplifier) {
        return new MobEffectInstance(type, duration, amplifier, true, false, true);
    }

    public static ParticleOptions particleFor(Strain strain) {
        return switch (strain) {
            case WHITE, DEER -> ParticleTypes.WHITE_ASH;
            case SHARK, SQUID -> ParticleTypes.BUBBLE_POP;
            case FOX, TIGER -> ParticleTypes.SMALL_FLAME;
            case DRAGON, SNAKE -> ParticleTypes.HAPPY_VILLAGER;
            default -> ParticleTypes.SQUID_INK;
        };
    }

    public static EntityType<? extends Mob> beastFor(Strain strain) {
        return switch (strain) {
            case WHITE -> ModEntities.WHITE_GOO_CAT.get();
            case SHARK -> ModEntities.GOO_SHARK.get();
            case FOX -> ModEntities.GOO_FOX.get();
            case TIGER -> ModEntities.GOO_TIGER.get();
            case DRAGON -> ModEntities.GOO_DRAGON.get();
            case BAT -> ModEntities.GOO_BAT.get();
            case SNAKE -> ModEntities.GOO_SNAKE.get();
            case SQUID -> ModEntities.GOO_SQUID.get();
            case DEER -> ModEntities.GOO_DEER.get();
            case DARK, NONE -> ModEntities.DARK_GOO_WOLF.get();
        };
    }

    /** Which strain (if any) the killer of something spreads. */
    private static Strain strainOf(Entity attacker) {
        if (attacker instanceof LatexBeast beast) return beast.strain();
        if (attacker instanceof Player player && isTransformed(player)) return get(player).strain();
        return Strain.NONE;
    }

    // ---- syncing ------------------------------------------------------------------------------

    private static InfectionSyncPayload payload(ServerPlayer player) {
        InfectionData d = get(player);
        return new InfectionSyncPayload(player.getId(), d.strain().ordinal(), d.transformed(), d.progress(), d.hybrid().ordinal());
    }

    /** Sends a player's state to themselves and everyone who can see them. */
    public static void sync(ServerPlayer player) {
        InfectionSyncPayload payload = payload(player);
        PacketDistributor.sendToPlayer(player, payload);
        PacketDistributor.sendToPlayersTrackingEntity(player, payload);
    }

    // ---- events -------------------------------------------------------------------------------


    /**
     * How the client answers {@link #beastStrain} for players, since the attachment only lives on the server.
     * Set by the client initializer.
     */
    public static Function<Player, Strain> clientLookup = p -> null;
    /** Like {@link #clientLookup}, for the second strain of a hybrid (NONE if there isn't one). */
    public static Function<Player, Strain> clientHybridLookup = p -> Strain.NONE;

    /** The beast strain a player is transformed into, or null. Works on either side. */
    public static Strain beastStrain(Player player) {
        if (player.level().isClientSide()) return clientLookup.apply(player);
        InfectionData data = get(player);
        return data.transformed() ? data.strain() : null;
    }

    /** True if the player is transformed into this strain, or a hybrid that includes it. Works on either side. */
    public static boolean hasForm(Player player, Strain strain) {
        Strain main = beastStrain(player);
        if (main == null) return false;
        if (main == strain) return true;
        Strain hybrid = player.level().isClientSide() ? clientHybridLookup.apply(player) : get(player).hybrid();
        return hybrid == strain;
    }

    private static final int CALL_COOLDOWN = 60;
    private static final Map<UUID, Long> LAST_CALL = new HashMap<>();

    /** A transformed player pressed the call key: howl, hiss or roar so everyone nearby hears it. */
    public static void call(ServerPlayer player) {
        Strain strain = beastStrain(player);
        if (strain == null || player.isSpectator() || !player.isAlive()) return;
        long now = player.serverLevel().getGameTime();
        Long last = LAST_CALL.get(player.getUUID());
        if (last != null && now - last < CALL_COOLDOWN && now >= last) return;
        LAST_CALL.put(player.getUUID(), now);
        player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.voice(strain).call(), SoundSource.PLAYERS, 2.0f, 0.95f + player.getRandom().nextFloat() * 0.1f);
        player.serverLevel().sendParticles(particleFor(strain), player.getX(), player.getEyeY(), player.getZ(), 8, 0.3, 0.2, 0.3, 0.02);
        com.latexoutbreak.anim.BeastActions.play(player, com.latexoutbreak.anim.BeastAction.HOWL);
    }

    /** Turns a mob (a villager, or a beast of another strain) into a beast of the given strain. */
    public static Mob convert(Mob mob, Strain strain) {
        Mob beast = mob.convertTo(beastFor(strain), false);
        if (beast == null) return null;
        beast.setHealth(beast.getMaxHealth());
        if (mob.level() instanceof ServerLevel world) {
            world.playSound(null, beast.blockPosition(), ModSounds.TRANSFORM.get(), SoundSource.HOSTILE, 1f, 1.1f);
            world.sendParticles(particleFor(strain), beast.getX(), beast.getY(0.5), beast.getZ(), 40, 0.3, 0.6, 0.3, 0.05);
        }
        return beast;
    }

    public static void init(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        var bus = NeoForge.EVENT_BUS;

        bus.addListener((ServerTickEvent.Post e) -> tick(e.getServer()));
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            LAST_CALL.remove(e.getEntity().getUUID());
            com.latexoutbreak.anim.BeastActions.forget(e.getEntity().getUUID());
        });
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) sync(p);
        });
        bus.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) sync(p);
        });
        bus.addListener((PlayerEvent.StartTracking e) -> {
            if (e.getTarget() instanceof ServerPlayer tracked && e.getEntity() instanceof ServerPlayer viewer) {
                PacketDistributor.sendToPlayer(viewer, payload(tracked));
            }
        });

        // Dying clears an unfinished infection. A full transformation stays.
        bus.addListener((PlayerEvent.PlayerRespawnEvent e) -> {
            if (!(e.getEntity() instanceof ServerPlayer newPlayer)) return;
            InfectionData data = get(newPlayer);
            if (!data.transformed() && data.progress() > 0) newPlayer.setData(DATA, InfectionData.CLEAN);
            sync(newPlayer);
        });

        // Fox forms always land on their feet.
        bus.addListener((LivingIncomingDamageEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p && e.getSource().is(DamageTypeTags.IS_FALL)
                    && isTransformed(p) && get(p).has(Strain.FOX)) {
                e.setCanceled(true);
            }
        });

        // Transformed players spread their strain with their attacks.
        bus.addListener((AttackEntityEvent e) -> {
            Player player = e.getEntity();
            if (!player.level().isClientSide && e.getTarget() instanceof ServerPlayer victim && isTransformed(player)
                    && player.getAttackStrengthScale(0.5f) > 0.9f) {
                infect(victim, get(player).strain(), 10);
            }
        });

        // Villagers killed by a latex beast (or a transformed player) become beasts themselves.
        bus.addListener((LivingDeathEvent e) -> {
            if (!(e.getEntity() instanceof Villager villager)) return;
            if (!villager.level().getGameRules().getBoolean(LatexOutbreak.DO_LATEX_INFECTION)) return;
            if (!com.latexoutbreak.LatexConfig.VILLAGER_CONVERSION.get()) return;
            Strain strain = strainOf(e.getSource().getEntity());
            if (strain == Strain.NONE) return;
            if (convert(villager, strain) != null) e.setCanceled(true);
        });
    }

    private Infection() { }
}
