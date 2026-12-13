package com.latexoutbreak.facility;

import com.latexoutbreak.LatexOutbreak;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Closing doors don't stop for anyone. Whatever stands in the doorway while a door shuts gets shoved out of it, and
 * hurt while the door is still moving; anything left inside a shut door is pushed clear.
 */
public final class DoorCrush {
    public static final ResourceKey<DamageType> CRUSH = ResourceKey.create(Registries.DAMAGE_TYPE, LatexOutbreak.id("door_crush"));
    public static final float DAMAGE = 4f;

    /**
     * @param box    the space the shut door fills
     * @param normal the direction straight through the door (either way)
     * @param moving true while the door is closing: it hurts as well as pushes
     */
    public static void apply(Level level, AABB box, Direction normal, boolean moving) {
        if (level.isClientSide) return;
        Vec3 n = Vec3.atLowerCornerOf(normal.getNormal());
        Vec3 centre = box.getCenter();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box.deflate(0.02), LivingEntity::isAlive)) {
            if (e instanceof Player p && (p.isSpectator() || p.getAbilities().flying)) continue;
            double side = e.position().subtract(centre).dot(n);
            Vec3 out = n.scale(side >= 0 ? 1 : -1);
            e.setDeltaMovement(e.getDeltaMovement().multiply(0.5, 1, 0.5).add(out.scale(moving ? 0.35 : 0.2)));
            e.hurtMarked = true;
            // mobs that ignore velocity (or are wedged) are lifted straight out of the door's box, to the nearer side if
            // there's room there, otherwise to the other
            nudge(level, e, box, normal.getAxis(), side >= 0 ? n : n.reverse());
            if (moving && e.invulnerableTime <= 0) {
                e.hurt(source(level), DAMAGE);
            }
        }
    }

    private static void nudge(Level level, LivingEntity e, AABB box, Direction.Axis axis, Vec3 first) {
        for (Vec3 dir : new Vec3[]{first, first.reverse()}) {
            boolean positive = dir.get(axis) > 0;
            double depth = positive ? box.max(axis) - e.getBoundingBox().min(axis) : e.getBoundingBox().max(axis) - box.min(axis);
            if (depth <= 0) return;
            Vec3 shift = dir.scale(depth + 0.01);
            if (depth < 1.5 && level.noCollision(e, e.getBoundingBox().move(shift))) {
                e.teleportTo(e.getX() + shift.x, e.getY() + shift.y, e.getZ() + shift.z);
                return;
            }
        }
    }

    public static DamageSource source(Level level) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(CRUSH));
    }

    private DoorCrush() { }
}
