package com.latexoutbreak;

import com.latexoutbreak.entity.AbstractLatexBeast;
import com.latexoutbreak.entity.LatexBeast;
import com.latexoutbreak.entity.ModEntities;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.projectile.Projectile;
import java.lang.reflect.Method;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Balance for TACZ (Timeless and Classics Zero) guns. Nothing here links against TACZ: it's detected by its mod id, and
 * its bullets by the "tacz" namespace of their entity or damage type. Guns fire fast and hit hard, so with TACZ
 * installed the infected get more health ("survival horror": a basic creature takes about 6-8 rifle body shots, a
 * heavy one about 15), extra damage from headshots, a little less from body shots, a flinch when hit, and they come
 * running at the sound of gunfire.
 */
public final class GunCompat {
    public static final String TACZ = "tacz";
    private static final ResourceLocation HEALTH = LatexOutbreak.id("gun_health");
    private static final String FLINCH_TAG = "latexoutbreak_flinch";
    private static final int FLINCH_COOLDOWN = 30;
    private static final int ALERT_COOLDOWN = 10;
    /** A silenced gun is heard this fraction as far. */
    private static final double SILENCED = 0.25;
    /** True once TACZ's own hurt event is hooked: it says exactly whether a hit was a headshot. */
    private static boolean exactHeadshots;

    /** Max health with gun balance on (before juvenile, alpha, rivalry and config multipliers). */
    private static final Map<EntityType<?>, Double> GUN_HEALTH = new HashMap<>();
    private static final Map<UUID, Long> LAST_ALERT = new HashMap<>();
    private static Boolean loaded;

    public static boolean taczLoaded() {
        if (loaded == null) loaded = ModList.get() != null && ModList.get().isLoaded(TACZ);
        return loaded;
    }

    public static boolean active() {
        return taczLoaded() && LatexConfig.GUN_BALANCE.get();
    }

    private static Map<EntityType<?>, Double> table() {
        if (GUN_HEALTH.isEmpty()) {
            GUN_HEALTH.put(ModEntities.GOO_BAT.get(), 16.0);        // small and fast: hard enough to hit already
            GUN_HEALTH.put(ModEntities.WHITE_GOO_CAT.get(), 30.0);
            GUN_HEALTH.put(ModEntities.GOO_FOX.get(), 34.0);
            GUN_HEALTH.put(ModEntities.GOO_SNAKE.get(), 38.0);
            GUN_HEALTH.put(ModEntities.GOO_SQUID.get(), 38.0);
            GUN_HEALTH.put(ModEntities.GOO_DEER.get(), 42.0);
            GUN_HEALTH.put(ModEntities.GOO_SHARK.get(), 44.0);
            GUN_HEALTH.put(ModEntities.DARK_GOO_WOLF.get(), 46.0);
            GUN_HEALTH.put(ModEntities.GOO_DRAGON.get(), 60.0);
            GUN_HEALTH.put(ModEntities.GOO_TIGER.get(), 84.0);    // the heavy: about 15 rifle body shots
        }
        return GUN_HEALTH;
    }

    /** Called by Balance when a creature joins a world: adds (or removes) the gun-balance health. */
    static void applyHealth(LivingEntity living) {
        AttributeInstance health = living.getAttribute(Attributes.MAX_HEALTH);
        if (health == null) return;
        health.removeModifier(HEALTH);
        if (!active()) return;
        Double target = table().get(living.getType());
        if (target == null) return;
        double extra = target * LatexConfig.GUN_HEALTH.get() - health.getBaseValue();
        if (extra != 0) health.addPermanentModifier(new AttributeModifier(HEALTH, extra, AttributeModifier.Operation.ADD_VALUE));
    }

    static void init() {
        NeoForge.EVENT_BUS.addListener(GunCompat::onDamage);
        NeoForge.EVENT_BUS.addListener(GunCompat::onBullet);
        if (taczLoaded()) hookTacz();
    }

    /**
     * Listens to TACZ's EntityHurtByGunEvent.Pre through reflection, so this mod needs no TACZ classes to build or run.
     * The event says whether TACZ counted the hit as a headshot; the damage is adjusted there, before TACZ applies it.
     */
    @SuppressWarnings("unchecked")
    private static void hookTacz() {
        try {
            Class<? extends Event> pre = (Class<? extends Event>) Class.forName("com.tacz.guns.api.event.common.EntityHurtByGunEvent$Pre");
            Method hurt = pre.getMethod("getHurtEntity");
            Method side = pre.getMethod("getLogicalSide");
            Method head = pre.getMethod("isHeadShot");
            Method getMul = pre.getMethod("getHeadshotMultiplier");
            Method setMul = pre.getMethod("setHeadshotMultiplier", float.class);
            Method getBase = pre.getMethod("getBaseAmount");
            Method setBase = pre.getMethod("setBaseAmount", float.class);
            NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, (Class<Event>) pre, ev -> {
                try {
                    if (!active() || !(hurt.invoke(ev) instanceof LatexBeast) || !String.valueOf(side.invoke(ev)).equals("SERVER")) return;
                    if ((boolean) head.invoke(ev)) {
                        setMul.invoke(ev, (float) ((float) getMul.invoke(ev) * LatexConfig.GUN_HEADSHOT.get()));
                    } else {
                        setBase.invoke(ev, (float) ((float) getBase.invoke(ev) * (1 - LatexConfig.GUN_BODY_REDUCTION.get())));
                    }
                } catch (ReflectiveOperationException ex) {
                    LatexOutbreak.LOGGER.debug("TACZ hurt event", ex);
                }
            });
            exactHeadshots = true;
            LatexOutbreak.LOGGER.info("TACZ found: gun balance for the infected is on");
        } catch (ReflectiveOperationException | LinkageError ex) {
            LatexOutbreak.LOGGER.warn("TACZ found but its hurt event couldn't be hooked; guessing headshots from the bullet's path", ex);
        }
    }

    // ---- damage --------------------------------------------------------------------------------

    public static boolean isBullet(DamageSource source) {
        if (source.typeHolder().unwrapKey().map(k -> k.location().getNamespace().equals(TACZ)).orElse(false)) return true;
        Entity direct = source.getDirectEntity();
        return direct != null && BuiltInRegistries.ENTITY_TYPE.getKey(direct.getType()).getNamespace().equals(TACZ);
    }

    /** Did the bullet hit the top of the target, where the head is? Works out where its path crosses the hitbox. */
    static boolean isHeadshot(LivingEntity target, DamageSource source) {
        AABB box = target.getBoundingBox();
        double y;
        Entity bullet = source.getDirectEntity();
        if (bullet != null && bullet != source.getEntity()) {
            Vec3 at = bullet.position();
            Vec3 v = bullet.getDeltaMovement();
            y = box.inflate(0.2).clip(at.subtract(v.scale(2)), at.add(v.scale(2))).map(p -> p.y).orElse(at.y);
        } else if (source.getSourcePosition() != null) {
            y = source.getSourcePosition().y;
        } else {
            return false;
        }
        double head = Math.min(0.55, box.getYsize() * 0.28);
        return y >= box.maxY - head;
    }

    private static void onDamage(LivingIncomingDamageEvent e) {
        LivingEntity target = e.getEntity();
        if (target.level().isClientSide() || !(target instanceof LatexBeast) || !active() || !isBullet(e.getSource())) return;
        if (!exactHeadshots) {
            if (isHeadshot(target, e.getSource())) {
                e.setAmount((float) (e.getAmount() * LatexConfig.GUN_HEADSHOT.get()));
            } else {
                e.setAmount((float) (e.getAmount() * (1 - LatexConfig.GUN_BODY_REDUCTION.get())));
            }
        }
        if (LatexConfig.GUN_FLINCH.get() && target instanceof Mob mob && mob.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) < 0.35) {
            long now = mob.level().getGameTime();
            long last = mob.getPersistentData().getLong(FLINCH_TAG);
            if (now - last >= FLINCH_COOLDOWN || now < last) {
                mob.getPersistentData().putLong(FLINCH_TAG, now);
                mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 12, 3, false, false, false));
                mob.getNavigation().stop();
            }
        }
    }

    // ---- gunshot noise -------------------------------------------------------------------------

    private static void onBullet(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide() || !(e.getEntity() instanceof Projectile bullet) || !active()) return;
        if (!BuiltInRegistries.ENTITY_TYPE.getKey(bullet.getType()).getNamespace().equals(TACZ)) return;
        int radius = LatexConfig.GUN_ALERT_RADIUS.get();
        if (bullet.getOwner() instanceof LivingEntity owner) nearMisses(owner, bullet);
        if (radius <= 0 || !(bullet.getOwner() instanceof LivingEntity shooter)) return;
        long now = e.getLevel().getGameTime();
        Long last = LAST_ALERT.get(shooter.getUUID());
        if (last != null && now - last < ALERT_COOLDOWN && now >= last) return;
        LAST_ALERT.put(shooter.getUUID(), now);
        if (LAST_ALERT.size() > 256) LAST_ALERT.clear();
        Noise.alert(shooter, silenced(shooter.getMainHandItem(), e.getLevel()) ? radius * SILENCED : radius);
    }

    /** Creatures a bullet is about to pass close to know they're being shot at, hit or not. */
    private static void nearMisses(LivingEntity shooter, Projectile bullet) {
        Vec3 from = shooter.getEyePosition();
        Vec3 v = bullet.getDeltaMovement();
        Vec3 dir = v.lengthSqr() > 1e-4 ? v.normalize() : shooter.getViewVector(1f);
        for (AbstractLatexBeast beast : shooter.level().getEntitiesOfClass(AbstractLatexBeast.class, shooter.getBoundingBox().inflate(48),
                b -> b.isAlive() && b.brain() != null && b.brain().prey() == shooter)) {
            Vec3 rel = beast.getBoundingBox().getCenter().subtract(from);
            double along = rel.dot(dir);
            if (along > 0 && rel.subtract(dir.scale(along)).lengthSqr() < 2.2 * 2.2) beast.brain().shotAt(shooter);
        }
    }

    /** A gun with a silencer or suppressor fitted (TACZ keeps its attachments in the item's data). */
    static boolean silenced(ItemStack gun, Level level) {
        if (gun.isEmpty()) return false;
        try {
            String data = gun.save(level.registryAccess()).toString().toLowerCase(java.util.Locale.ROOT);
            return data.contains("silencer") || data.contains("suppressor");
        } catch (RuntimeException ex) {
            return false;
        }
    }

    private GunCompat() { }
}
