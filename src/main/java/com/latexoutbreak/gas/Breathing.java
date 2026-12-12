package com.latexoutbreak.gas;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Masks and hazmat hoods carry a filter (the FILTER component: seconds of gas left, times 20). Breathing gas through a
 * working filter wears it down instead of infecting you. Swap in a fresh Gas Filter by using one while you wear the mask.
 */
public final class Breathing {
    /** Five minutes of breathing gas. */
    public static final int MAX = 6000;

    /** Called once a second while {@code player} breathes gas. True if their filter caught it. */
    public static boolean filtered(ServerPlayer player) {
        ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
        Integer filter = head.get(GasRegistry.FILTER.get());
        if (filter == null) return false;
        if (filter <= 0) {
            if (player.tickCount % 100 < 20) {
                player.displayClientMessage(Component.translatable("message.latexoutbreak.filter_clogged").withStyle(ChatFormatting.RED), true);
            }
            return false;
        }
        int left = Math.max(0, filter - 20);
        head.set(GasRegistry.FILTER.get(), left);
        if (left == 0) {
            player.displayClientMessage(Component.translatable("message.latexoutbreak.filter_clogged").withStyle(ChatFormatting.RED), true);
            player.level().playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 1f, 0.5f);
        }
        return true;
    }

    /** 0..1 reading of the gas at {@code p}, including faint traces up to {@code reach} blocks beyond a cloud's edge. */
    public static float sense(net.minecraft.world.level.Level level, Vec3 p, double reach) {
        float best = 0;
        for (GasCloud c : level.getEntitiesOfClass(GasCloud.class, new net.minecraft.world.phys.AABB(p, p).inflate(5 + reach))) {
            float r = c.radius();
            double d = p.distanceTo(c.position());
            float v;
            if (d <= r) v = (float) (c.amount() / GasCloud.MAX * (1 - 0.6 * d / r));
            else v = (float) (c.amount() / GasCloud.MAX * 0.4 * Math.max(0, 1 - (d - r) / reach));
            best = Math.max(best, v);
        }
        return Math.min(1, best);
    }

    private Breathing() { }
}
