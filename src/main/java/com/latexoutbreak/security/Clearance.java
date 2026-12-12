package com.latexoutbreak.security;

import com.latexoutbreak.facility.KeycardItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Keycard clearance levels. A card opens anything that needs its level or lower. */
public enum Clearance {
    GREEN(1, 0x3ec46d, ChatFormatting.GREEN),
    AMBER(2, 0xffb02e, ChatFormatting.GOLD),
    RED(3, 0xe8423a, ChatFormatting.RED);

    public final int level;
    public final int color;
    public final ChatFormatting format;

    Clearance(int level, int color, ChatFormatting format) {
        this.level = level;
        this.color = color;
        this.format = format;
    }

    public static Clearance of(int level) {
        return values()[Math.max(1, Math.min(3, level)) - 1];
    }

    /** The clearance of a keycard, or 0 if the stack isn't one. */
    public static int level(ItemStack stack) {
        return stack.getItem() instanceof KeycardItem card ? card.clearance().level : 0;
    }

    public Component title() {
        return Component.translatable("clearance.latexoutbreak." + name().toLowerCase()).withStyle(format);
    }
}
