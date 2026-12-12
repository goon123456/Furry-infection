package com.latexoutbreak.lab;

import com.latexoutbreak.infection.Strain;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** A vial of one strain's serum, made in the centrifuge. Fill a syringe from it. */
public class SerumVialItem extends Item {
    public SerumVialItem(Properties properties) {
        super(properties);
    }

    public static Strain strain(ItemStack stack) {
        return stack.getOrDefault(LabRegistry.STRAIN.get(), Strain.NONE);
    }

    @Override
    public Component getName(ItemStack stack) {
        Strain strain = strain(stack);
        if (strain == Strain.NONE) return super.getName(stack);
        return Component.translatable("item.latexoutbreak.serum_vial.of",
                Component.translatable("strain.latexoutbreak." + strain.id())).withStyle(strain.color());
    }
}
