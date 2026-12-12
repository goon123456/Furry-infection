package com.latexoutbreak.entity;

import com.latexoutbreak.infection.Infection;
import com.latexoutbreak.infection.Strain;
import com.latexoutbreak.item.ModItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** A glob of goo spat by dragons. Infects whoever it hits. */
public class GooSpitEntity extends ThrowableItemProjectile {
    public GooSpitEntity(EntityType<? extends GooSpitEntity> type, Level world) {
        super(type, world);
    }

    public GooSpitEntity(Level world, LivingEntity owner) {
        super(ModEntities.GOO_SPIT.get(), owner, world);
    }

    @Override
    protected Item getDefaultItem() { return ModItems.GOO_SPIT.get(); }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && !(entity instanceof LatexBeast);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        Entity target = hit.getEntity();
        LivingEntity owner = getOwner() instanceof LivingEntity l ? l : null;
        target.hurt(damageSources().mobProjectile(this, owner), 4.0f);
        if (target instanceof ServerPlayer player) Infection.infect(player, Strain.DRAGON, 8);
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (level() instanceof ServerLevel world) {
            world.sendParticles(ParticleTypes.ITEM_SLIME, getX(), getY(), getZ(), 12, 0.2, 0.2, 0.2, 0.05);
            discard();
        }
    }
}
