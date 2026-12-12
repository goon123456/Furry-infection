package com.latexoutbreak.entity;

import com.latexoutbreak.infection.Infection;
import com.latexoutbreak.infection.Strain;
import com.latexoutbreak.item.ModItems;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.thrown.ThrownItemEntity;
import net.minecraft.item.Item;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.world.World;

/** A glob of goo spat by dragons. Infects whoever it hits. */
public class GooSpitEntity extends ThrownItemEntity {
    public GooSpitEntity(EntityType<? extends GooSpitEntity> type, World world) {
        super(type, world);
    }

    public GooSpitEntity(World world, LivingEntity owner) {
        super(ModEntities.GOO_SPIT, owner, world);
    }

    @Override
    protected Item getDefaultItem() { return ModItems.GOO_SPIT; }

    @Override
    protected boolean canHit(Entity entity) {
        return super.canHit(entity) && !(entity instanceof LatexBeast);
    }

    @Override
    protected void onEntityHit(EntityHitResult hit) {
        super.onEntityHit(hit);
        Entity target = hit.getEntity();
        LivingEntity owner = getOwner() instanceof LivingEntity l ? l : null;
        target.damage(getDamageSources().mobProjectile(this, owner), 4.0f);
        if (target instanceof ServerPlayerEntity player) Infection.infect(player, Strain.DRAGON, 8);
    }

    @Override
    protected void onCollision(HitResult hit) {
        super.onCollision(hit);
        if (getWorld() instanceof ServerWorld world) {
            world.spawnParticles(ParticleTypes.ITEM_SLIME, getX(), getY(), getZ(), 12, 0.2, 0.2, 0.2, 0.05);
            discard();
        }
    }
}
