package com.latexoutbreak.compat;

import com.latexoutbreak.LatexConfig;
import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.infection.Infection;
import com.latexoutbreak.infection.Strain;
import com.latexoutbreak.item.ModItems;
import com.latexoutbreak.lab.CentrifugeRecipes;
import com.latexoutbreak.lab.LabRegistry;
import com.latexoutbreak.research.ResearchRegistry;
import com.latexoutbreak.research.StrainCureItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * What the recipe viewers (JEI and EMI) show beyond normal crafting: centrifuge spins, what studying each strain at
 * the Research Table unlocks, and short notes on items that are used rather than crafted. Shared by both plugins.
 */
public final class RecipeViewerData {
    public record Spin(ItemStack input, ItemStack output) { }

    /** Studying {@code samples} unlocks {@code unlocks}; {@code strain} is NONE for the milestone unlocks. */
    public record Study(Strain strain, List<ItemStack> samples, int needed, List<ItemStack> unlocks, Component note) { }

    public record Info(List<ItemStack> items, Component text) { }

    public static List<Spin> spins() {
        List<Spin> out = new ArrayList<>();
        for (Map.Entry<Item, Strain> e : sortedSamples()) {
            out.add(new Spin(new ItemStack(e.getKey()), CentrifugeRecipes.result(new ItemStack(e.getKey()))));
        }
        for (Item base : List.of(LabRegistry.ANTISERUM_BASE.get(), LabRegistry.PURIFIED_ANTISERUM_BASE.get())) {
            out.add(new Spin(new ItemStack(base), CentrifugeRecipes.result(new ItemStack(base))));
        }
        return out;
    }

    public static List<Study> studies() {
        List<Study> out = new ArrayList<>();
        int samples = LatexConfig.RESEARCH_SAMPLES.get();
        for (Map.Entry<Item, Strain> e : sortedSamples()) {
            Strain strain = e.getValue();
            out.add(new Study(strain, List.of(new ItemStack(e.getKey()), LabRegistry.serumVial(strain)), samples,
                    List.of(StrainCureItem.of(strain)),
                    Component.translatable("recipe_viewer.latexoutbreak.study_samples", samples, Infection.strainName(strain))));
        }
        List<ItemStack> anySample = new ArrayList<>();
        for (Map.Entry<Item, Strain> e : sortedSamples()) anySample.add(new ItemStack(e.getKey()));
        int immunity = LatexConfig.IMMUNITY_SERUM_STRAINS.get();
        out.add(new Study(Strain.NONE, anySample, immunity, List.of(new ItemStack(ResearchRegistry.IMMUNITY_SERUM.get())),
                Component.translatable("recipe_viewer.latexoutbreak.study_strains", immunity)));
        int hazmat = LatexConfig.HAZMAT_STRAINS.get();
        out.add(new Study(Strain.NONE, anySample, hazmat, List.of(new ItemStack(ResearchRegistry.HAZMAT_HELMET.get()),
                new ItemStack(ResearchRegistry.HAZMAT_CHESTPLATE.get()), new ItemStack(ResearchRegistry.HAZMAT_LEGGINGS.get()),
                new ItemStack(ResearchRegistry.HAZMAT_BOOTS.get())),
                Component.translatable("recipe_viewer.latexoutbreak.study_strains", hazmat)));
        return out;
    }

    public static List<Info> infos() {
        List<Info> out = new ArrayList<>();
        for (Map.Entry<Item, Strain> e : sortedSamples()) {
            Component creature = Infection.beastFor(e.getValue()).getDescription();
            out.add(new Info(List.of(new ItemStack(e.getKey())), Component.translatable("info.latexoutbreak.sample", creature)));
        }
        List<ItemStack> vials = new ArrayList<>();
        for (Strain s : Strain.values()) if (s != Strain.NONE) vials.add(LabRegistry.serumVial(s));
        out.add(new Info(vials, Component.translatable("info.latexoutbreak.serum_vial")));
        info(out, "syringe", "syringe");
        info(out, "trap_dart", "trap_dart");
        info(out, "dart_pistol", "trap_dart");
        info(out, "cage", "cage");
        info(out, "cryo_chamber", "cryo_chamber");
        info(out, "centrifuge", "centrifuge");
        info(out, "research_table", "research_table");
        info(out, "facility_linker", "facility_linker");
        info(out, "keycard", "keycard");
        info(out, "keycard_amber", "keycard");
        info(out, "keycard_red", "keycard");
        info(out, "dark_goo_puddle", "puddle");
        info(out, "white_goo_puddle", "puddle");
        out.add(new Info(List.of(new ItemStack(ModItems.ANTISERUM.get()), new ItemStack(ModItems.PURIFIED_ANTISERUM.get())),
                Component.translatable("info.latexoutbreak.antiserum")));
        return out;
    }

    private static void info(List<Info> out, String item, String text) {
        Item it = BuiltInRegistries.ITEM.get(LatexOutbreak.id(item));
        if (it != net.minecraft.world.item.Items.AIR) {
            out.add(new Info(List.of(new ItemStack(it)), Component.translatable("info.latexoutbreak." + text)));
        }
    }

    /** Creature drops in strain order, so the pages read the same every time. */
    private static List<Map.Entry<Item, Strain>> sortedSamples() {
        List<Map.Entry<Item, Strain>> list = new ArrayList<>(CentrifugeRecipes.samples().entrySet());
        list.sort(Comparator.comparingInt(e -> e.getValue().ordinal()));
        return list;
    }

    /** Items whose strain (or syringe contents) makes them different things, for the viewers' item lists. */
    public static List<Item> strainItems() {
        return List.of(LabRegistry.SERUM_VIAL.get(), ResearchRegistry.STRAIN_CURE.get(), LabRegistry.SYRINGE_ITEM.get());
    }

    private RecipeViewerData() { }
}
