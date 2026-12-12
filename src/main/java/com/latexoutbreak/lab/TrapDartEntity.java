package com.latexoutbreak.lab;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;

/** A tranquilizer dart. Enough of them knock a creature or player out. */
public class TrapDartEntity extends ThrowableItemProjectile {
    public TrapDartEntity(EntityType<? extends TrapDartEntity> type, Level level) {
        super(type, level);
    }

    public TrapDartEntity(Level level, LivingEntity shooter) {
        super(LabRegistry.TRAP_DART.get(), shooter, level);
    }

    public TrapDartEntity(Level level, double x, double y, double z) {
        super(LabRegistry.TRAP_DART.get(), x, y, z, level);
    }

    @Override
    protected Item getDefaultItem() {
        return LabRegistry.TRAP_DART_ITEM.get();
    }

    @Override
    protected double getDefaultGravity() {
        return 0.01;
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (level().isClientSide || !(hit.getEntity() instanceof LivingEntity target)) return;
        target.hurt(damageSources().thrown(this, getOwner()), 1.0f);
        Capture.dart(target, getOwner());
        discard();
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        if (level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.CRIT, getX(), getY(), getZ(), 4, 0.05, 0.05, 0.05, 0.05);
            // Darts that miss can usually be picked back up.
            if (random.nextFloat() < 0.6f) {
                level.addFreshEntity(new ItemEntity(level, getX(), getY(), getZ(), new ItemStack(getDefaultItem())));
            }
            discard();
        }
    }
}
