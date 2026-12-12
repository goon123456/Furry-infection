package com.latexoutbreak.lab;

import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.level.Level;

/** Ammunition for the dart pistol, and for dispensers. */
public class TrapDartItem extends Item implements ProjectileItem {
    public TrapDartItem(Properties properties) {
        super(properties);
    }

    @Override
    public Projectile asProjectile(Level level, Position pos, ItemStack stack, Direction direction) {
        return new TrapDartEntity(level, pos.x(), pos.y(), pos.z());
    }

    @Override
    public DispenseConfig createDispenseConfig() {
        return DispenseConfig.builder().power(2.0f).uncertainty(2.0f).build();
    }
}
