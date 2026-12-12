package com.latexoutbreak.lab;

import com.latexoutbreak.LatexOutbreak;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Darts, knockouts and restraint. A "restrained" creature or player is knocked out, locked in a cage or frozen in a
 * cryo chamber: it can't fight, use items or break free on its own. Only someone else can open the cage or chamber.
 */
public final class Capture {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, LatexOutbreak.MOD_ID);

    /** Synced to clients so knocked-out creatures and players can be drawn lying down. */
    public static final Supplier<AttachmentType<Boolean>> KNOCKED_OUT = ATTACHMENTS.register("knocked_out",
            () -> AttachmentType.builder(() -> false).sync(ByteBufCodecs.BOOL).build());

    /** Darts that hit recently: count and the game time of the last hit. Server only, not saved. */
    private record Sedation(int darts, long lastHit) { }
    private static final Supplier<AttachmentType<Sedation>> SEDATION = ATTACHMENTS.register("sedation",
            () -> AttachmentType.builder(() -> new Sedation(0, 0)).build());

    /** Players currently held in a cryo chamber, with the last tick a chamber held them. */
    private static final Map<UUID, Long> FROZEN = new HashMap<>();

    /** How long darts stay in the blood: a new dart after this many ticks starts the count again. */
    private static final int SEDATION_WINDOW = 200;
    public static final int MOB_KNOCKOUT_TICKS = 20 * 40;
    public static final int PLAYER_KNOCKOUT_TICKS = 20 * 20;

    // ---- queries -------------------------------------------------------------------------------

    public static Holder<net.minecraft.world.effect.MobEffect> effect() {
        return LabRegistry.KNOCKED_OUT;
    }

    public static boolean isKnockedOut(LivingEntity e) {
        return e.hasEffect(effect());
    }

    public static boolean isCaged(Entity e) {
        return e.getVehicle() instanceof CageEntity;
    }

    public static boolean isFrozen(Entity e) {
        Long last = FROZEN.get(e.getUUID());
        return last != null && e.level() instanceof ServerLevel level && level.getGameTime() - last <= 5;
    }

    public static boolean isRestrained(Entity e) {
        if (e instanceof LivingEntity living && isKnockedOut(living)) return true;
        return isCaged(e) || isFrozen(e);
    }

    /** Called every tick by the chamber holding this player. */
    static void markFrozen(ServerPlayer player) {
        FROZEN.put(player.getUUID(), player.serverLevel().getGameTime());
    }

    static void unfreeze(Player player) {
        FROZEN.remove(player.getUUID());
    }

    /** Darts needed to knock something out: players take 3, creatures 2 to 5 depending on their health. */
    public static int dartsNeeded(LivingEntity target) {
        if (target instanceof Player) return 3;
        return Math.max(2, Math.min(5, (int) Math.ceil(target.getMaxHealth() / 9.0)));
    }

    // ---- changes -------------------------------------------------------------------------------

    /** A trap dart hit this target. */
    public static void dart(LivingEntity target, Entity shooter) {
        if (!(target.level() instanceof ServerLevel level) || isRestrained(target)) return;
        long now = level.getGameTime();
        Sedation s = target.getData(SEDATION);
        int darts = (now - s.lastHit() > SEDATION_WINDOW ? 0 : s.darts()) + 1;
        int needed = dartsNeeded(target);
        level.playSound(null, target.blockPosition(), SoundEvents.PLAYER_HURT_SWEET_BERRY_BUSH, SoundSource.NEUTRAL, 0.8f, 1.6f);
        if (target instanceof net.minecraft.world.entity.npc.AbstractVillager villager && shooter instanceof Player p) {
            VillagerReactions.darted(villager, p);
        }
        if (darts >= needed) {
            target.setData(SEDATION, new Sedation(0, now));
            knockOut(target, target instanceof Player ? PLAYER_KNOCKOUT_TICKS : MOB_KNOCKOUT_TICKS);
        } else {
            target.setData(SEDATION, new Sedation(darts, now));
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SEDATION_WINDOW, darts - 1));
            if (shooter instanceof ServerPlayer p) {
                p.displayClientMessage(Component.translatable("message.latexoutbreak.dart_hit", darts, needed)
                        .withStyle(ChatFormatting.AQUA), true);
            }
        }
    }

    public static void knockOut(LivingEntity target, int ticks) {
        target.addEffect(new MobEffectInstance(effect(), ticks, 0, false, true, true));
        if (target.level() instanceof ServerLevel level) {
            level.playSound(null, target.blockPosition(), SoundEvents.FOX_SLEEP, SoundSource.NEUTRAL, 1.2f, 0.6f);
            level.sendParticles(ParticleTypes.CLOUD, target.getX(), target.getEyeY(), target.getZ(), 10, 0.3, 0.2, 0.3, 0.01);
        }
        if (target instanceof ServerPlayer p) {
            p.displayClientMessage(Component.translatable("message.latexoutbreak.knocked_out").withStyle(ChatFormatting.AQUA), true);
        }
    }

    public static void wakeUp(LivingEntity target) {
        target.removeEffect(effect());
    }

    /** Stops a mob from hunting or moving on its own. */
    static void pacify(Mob mob) {
        mob.getNavigation().stop();
        mob.setTarget(null);
        mob.setAggressive(false);
        mob.setZza(0);
        mob.setXxa(0);
    }

    // ---- events --------------------------------------------------------------------------------

    private static void cancelIfRestrained(Player player, ICancellableEvent event) {
        if (isRestrained(player)) event.setCanceled(true);
    }

    public static void init(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        VillagerReactions.init();
        var bus = NeoForge.EVENT_BUS;

        // Keep the synced "knocked out" flag in step with the effect.
        bus.addListener((MobEffectEvent.Added e) -> {
            if (e.getEffectInstance().getEffect().equals(effect()) && !e.getEntity().level().isClientSide) {
                e.getEntity().setData(KNOCKED_OUT, true);
            }
        });
        bus.addListener((MobEffectEvent.Remove e) -> {
            if (e.getEffect().equals(effect()) && !e.getEntity().level().isClientSide) e.getEntity().setData(KNOCKED_OUT, false);
        });
        bus.addListener((MobEffectEvent.Expired e) -> {
            if (e.getEffectInstance() != null && e.getEffectInstance().getEffect().equals(effect()) && !e.getEntity().level().isClientSide) {
                e.getEntity().setData(KNOCKED_OUT, false);
            }
        });

        // Restrained players can't fight, use or break anything.
        bus.addListener((AttackEntityEvent e) -> cancelIfRestrained(e.getEntity(), e));
        bus.addListener((PlayerInteractEvent.RightClickItem e) -> cancelIfRestrained(e.getEntity(), e));
        bus.addListener((PlayerInteractEvent.RightClickBlock e) -> cancelIfRestrained(e.getEntity(), e));
        bus.addListener((PlayerInteractEvent.LeftClickBlock e) -> cancelIfRestrained(e.getEntity(), e));
        bus.addListener((PlayerInteractEvent.EntityInteract e) -> cancelIfRestrained(e.getEntity(), e));
        bus.addListener((PlayerInteractEvent.EntityInteractSpecific e) -> cancelIfRestrained(e.getEntity(), e));
        bus.addListener((PlayerEvent.BreakSpeed e) -> cancelIfRestrained(e.getEntity(), e));

        // Nothing restrained can hurt anyone (covers melee, spit and other projectiles).
        bus.addListener((LivingIncomingDamageEvent e) -> {
            Entity attacker = e.getSource().getEntity();
            if (attacker != null && attacker != e.getEntity() && isRestrained(attacker)) e.setCanceled(true);
        });

        // You can't climb out of a cage. Someone else has to open it.
        bus.addListener((EntityMountEvent e) -> {
            if (e.isDismounting() && e.getEntityBeingMounted() instanceof CageEntity cage && !cage.isReleasing()
                    && e.getEntityMounting().isAlive() && !cage.isRemoved() && !e.getEntityMounting().isRemoved()) {
                e.setCanceled(true);
            }
        });

        // Caged creatures sit still.
        bus.addListener((EntityTickEvent.Post e) -> {
            if (e.getEntity() instanceof Mob mob && !mob.level().isClientSide && isCaged(mob)) pacify(mob);
        });

        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> FROZEN.remove(e.getEntity().getUUID()));
    }

    private Capture() { }
}
