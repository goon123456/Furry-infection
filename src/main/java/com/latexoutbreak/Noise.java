package com.latexoutbreak;

import com.latexoutbreak.entity.LatexBeast;
import com.latexoutbreak.entity.brain.BeastBrain;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.VanillaGameEvent;
import org.jetbrains.annotations.Nullable;

/**
 * What the infected can hear. Every sound has a radius; creatures inside it that aren't already on someone's heels
 * come to look. They hear where a sound came from, not who made it, so a noise brings them to the spot and it's
 * their eyes that have to find you once they're there.
 * <p>
 * Ordinary play makes noise: running, landing a jump, doors, chests, breaking blocks, bows, explosions. Walking is
 * quiet and sneaking is silent. Gunfire, voice chat and facility alarms are loud. Something thrown that lands
 * somewhere else makes its noise there.
 */
public final class Noise {
    /** How far each vanilla game event carries, in blocks. Events not listed make no noise the infected care about. */
    private static final Map<Holder<GameEvent>, Float> LOUDNESS = new IdentityHashMap<>();

    public static final float WALK = 5, SPRINT = 13;

    static {
        LOUDNESS.put(GameEvent.STEP, WALK);
        LOUDNESS.put(GameEvent.SWIM, 5f);
        LOUDNESS.put(GameEvent.HIT_GROUND, 8f);
        LOUDNESS.put(GameEvent.SPLASH, 10f);
        LOUDNESS.put(GameEvent.BLOCK_OPEN, 10f);
        LOUDNESS.put(GameEvent.BLOCK_CLOSE, 10f);
        LOUDNESS.put(GameEvent.CONTAINER_OPEN, 7f);
        LOUDNESS.put(GameEvent.CONTAINER_CLOSE, 7f);
        LOUDNESS.put(GameEvent.BLOCK_ACTIVATE, 6f);
        LOUDNESS.put(GameEvent.BLOCK_DEACTIVATE, 6f);
        LOUDNESS.put(GameEvent.BLOCK_DESTROY, 9f);
        LOUDNESS.put(GameEvent.BLOCK_PLACE, 5f);
        LOUDNESS.put(GameEvent.PROJECTILE_SHOOT, 7f);
        LOUDNESS.put(GameEvent.PROJECTILE_LAND, 12f);
        LOUDNESS.put(GameEvent.EAT, 4f);
        LOUDNESS.put(GameEvent.DRINK, 4f);
        LOUDNESS.put(GameEvent.ENTITY_DAMAGE, 8f);
        LOUDNESS.put(GameEvent.NOTE_BLOCK_PLAY, 16f);
        LOUDNESS.put(GameEvent.JUKEBOX_PLAY, 24f);
        LOUDNESS.put(GameEvent.INSTRUMENT_PLAY, 32f);
        LOUDNESS.put(GameEvent.EXPLODE, 48f);
        LOUDNESS.put(GameEvent.LIGHTNING_STRIKE, 32f);
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener(Noise::onGameEvent);
    }

    private static void onGameEvent(VanillaGameEvent e) {
        if (e.getLevel().isClientSide()) return;
        Float base = LOUDNESS.get(e.getVanillaEvent());
        if (base == null) return;
        Entity cause = e.getCause();
        float radius = base;
        Holder<GameEvent> event = e.getVanillaEvent();
        if (cause instanceof Projectile) {
            // a thrown thing landing: nobody knows who threw it
            at(e.getLevel(), e.getEventPosition(), radius, null);
            return;
        }
        if (cause == null) {
            // blocks acting on their own (redstone doors, note blocks, TNT)
            if (event == GameEvent.EXPLODE || event == GameEvent.NOTE_BLOCK_PLAY || event == GameEvent.JUKEBOX_PLAY
                    || event == GameEvent.LIGHTNING_STRIKE) at(e.getLevel(), e.getEventPosition(), radius, null);
            return;
        }
        // The infected don't startle at each other or at the wildlife: only people.
        if (!(cause instanceof Player) && !(cause instanceof AbstractVillager)) return;
        LivingEntity who = (LivingEntity) cause;
        boolean footfall = event == GameEvent.STEP || event == GameEvent.SWIM || event == GameEvent.HIT_GROUND;
        if (footfall) {
            if (who.isSteppingCarefully()) return; // sneaking is silent
            if (event == GameEvent.STEP && who.isSprinting()) radius = SPRINT;
            if (event == GameEvent.HIT_GROUND && who.fallDistance < 1.5f) radius = WALK; // an ordinary jump
        }
        alert(who, e.getEventPosition(), radius);
    }

    /** A sound made by {@code source} where it stands. Call on the server thread. */
    public static void alert(LivingEntity source, double radius) {
        alert(source, source.position(), radius);
    }

    public static void alert(LivingEntity source, Vec3 pos, double radius) {
        if (source.level().isClientSide() || !source.isAlive()) return;
        if (source instanceof Player p && (p.isCreative() || p.isSpectator())) return;
        at(source.level(), pos, radius, source);
    }

    /** A sound at a place. {@code source} is who made it, or null if nobody could tell. */
    public static void at(Level level, Vec3 pos, double radius, @Nullable LivingEntity source) {
        if (radius <= 0 || level.isClientSide()) return;
        AABB box = AABB.ofSize(pos, radius * 2, radius * 2, radius * 2);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, box, m -> m instanceof LatexBeast && m.isAlive())) {
            BeastBrain brain = ((LatexBeast) mob).brain();
            if (brain != null) brain.hear(pos, source, radius);
        }
    }

    private Noise() { }
}
