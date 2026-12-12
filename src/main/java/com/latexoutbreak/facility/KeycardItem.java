package com.latexoutbreak.facility;

import com.latexoutbreak.security.Clearance;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** Opens security doors, card readers and anything else that needs its clearance level (or lower). */
public class KeycardItem extends Item {
    private final Clearance clearance;

    public KeycardItem(Clearance clearance, Properties properties) {
        super(properties);
        this.clearance = clearance;
    }

    public Clearance clearance() { return clearance; }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.latexoutbreak.keycard.level", clearance.title()).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.latexoutbreak.keycard.desc").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.latexoutbreak.keycard.set").withStyle(ChatFormatting.DARK_GRAY));
    }
}
