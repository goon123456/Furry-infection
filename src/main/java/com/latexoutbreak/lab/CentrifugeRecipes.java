package com.latexoutbreak.lab;

import com.latexoutbreak.infection.Strain;
import com.latexoutbreak.item.ModItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Map;

/** What the centrifuge makes: creature samples become serum, antiserum bases become antiserum. */
public final class CentrifugeRecipes {
    /** Each creature drop and the strain it carries. */
    public static Map<Item, Strain> samples() {
        return Map.of(
                ModItems.DARK_GOO.get(), Strain.DARK, ModItems.WHITE_GOO.get(), Strain.WHITE,
                ModItems.SHARK_TOOTH.get(), Strain.SHARK, ModItems.FOX_TAIL_TUFT.get(), Strain.FOX,
                ModItems.TIGER_CLAW.get(), Strain.TIGER, ModItems.DRAGON_SCALE.get(), Strain.DRAGON,
                ModItems.BAT_WING_MEMBRANE.get(), Strain.BAT, ModItems.SNAKE_FANG.get(), Strain.SNAKE,
                ModItems.GOO_INK_SAC.get(), Strain.SQUID, ModItems.DEER_ANTLER.get(), Strain.DEER);
    }

    /** The strain a research sample belongs to: a creature drop or a serum vial. NONE for anything else. */
    public static Strain sampleStrain(ItemStack stack) {
        if (stack.isEmpty()) return Strain.NONE;
        if (stack.is(LabRegistry.SERUM_VIAL.get())) return SerumVialItem.strain(stack);
        Strain strain = samples().get(stack.getItem());
        return strain == null ? Strain.NONE : strain;
    }

    /** The result of spinning one of this item, or EMPTY if the centrifuge can't use it. */
    public static ItemStack result(ItemStack input) {
        if (input.isEmpty()) return ItemStack.EMPTY;
        Strain strain = samples().get(input.getItem());
        if (strain != null) return LabRegistry.serumVial(strain);
        if (input.is(LabRegistry.ANTISERUM_BASE.get())) return new ItemStack(ModItems.ANTISERUM.get());
        if (input.is(LabRegistry.PURIFIED_ANTISERUM_BASE.get())) return new ItemStack(ModItems.PURIFIED_ANTISERUM.get());
        return ItemStack.EMPTY;
    }

    public static boolean accepts(ItemStack input) {
        return !result(input).isEmpty();
    }

    private CentrifugeRecipes() { }
}
