package com.latexoutbreak.research;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

/**
 * The Hazmat Suit keeps goo off your skin. Each piece blocks 22.5% of the infection from hits, spit and puddles; the
 * full suit blocks 90% and makes you immune to puddles. Every blocked splash wears the suit down a little.
 */
public final class Hazmat {
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    public static boolean isHazmat(ItemStack stack) {
        return stack.getItem() instanceof ArmorItem armor && armor.getMaterial().is(ResearchRegistry.HAZMAT_MATERIAL.getKey());
    }

    public static int pieces(LivingEntity entity) {
        int n = 0;
        for (EquipmentSlot slot : SLOTS) if (isHazmat(entity.getItemBySlot(slot))) n++;
        return n;
    }

    /** Infection left after the suit, for contact sources. {@code puddle} is true for standing in goo. */
    public static int reduce(ServerPlayer player, int amount, boolean puddle) {
        int pieces = pieces(player);
        if (pieces == 0 || amount <= 0) return amount;
        wear(player);
        if (puddle && pieces == 4) return 0;
        double left = amount * (1.0 - 0.225 * pieces);
        // Round randomly so small amounts still average out right.
        int whole = (int) left;
        if (player.getRandom().nextDouble() < left - whole) whole++;
        return whole;
    }

    private static void wear(ServerPlayer player) {
        EquipmentSlot slot = SLOTS[player.getRandom().nextInt(SLOTS.length)];
        ItemStack stack = player.getItemBySlot(slot);
        if (isHazmat(stack)) stack.hurtAndBreak(1, player, slot);
    }

    private Hazmat() { }
}
