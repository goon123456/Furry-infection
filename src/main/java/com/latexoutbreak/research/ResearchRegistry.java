package com.latexoutbreak.research;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.infection.Strain;
import net.minecraft.Util;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.List;

/** Registration for research: the Research Table, strain cures, the Immunity Serum and the Hazmat Suit. */
public final class ResearchRegistry {
    private static final String ID = LatexOutbreak.MOD_ID;
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister<ArmorMaterial> MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, ID);

    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> HAZMAT_MATERIAL = MATERIALS.register("hazmat", () -> new ArmorMaterial(
            Util.make(new EnumMap<>(ArmorItem.Type.class), m -> {
                m.put(ArmorItem.Type.BOOTS, 1);
                m.put(ArmorItem.Type.LEGGINGS, 2);
                m.put(ArmorItem.Type.CHESTPLATE, 3);
                m.put(ArmorItem.Type.HELMET, 1);
                m.put(ArmorItem.Type.BODY, 3);
            }), 12, SoundEvents.ARMOR_EQUIP_LEATHER, () -> Ingredient.of(ResearchRegistry.HAZMAT_FABRIC.get()),
            List.of(new ArmorMaterial.Layer(LatexOutbreak.id("hazmat"))), 0f, 0f));

    public static final DeferredBlock<ResearchTableBlock> RESEARCH_TABLE = BLOCKS.register("research_table", () -> new ResearchTableBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).strength(2.5f, 6f).sound(SoundType.METAL).noOcclusion().lightLevel(s -> 4)));
    public static final DeferredItem<net.minecraft.world.item.BlockItem> RESEARCH_TABLE_ITEM = ITEMS.registerSimpleBlockItem(RESEARCH_TABLE);

    public static final DeferredItem<StrainCureItem> STRAIN_CURE = ITEMS.register("strain_cure",
            () -> new StrainCureItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<ImmunitySerumItem> IMMUNITY_SERUM = ITEMS.register("immunity_serum",
            () -> new ImmunitySerumItem(new Item.Properties().stacksTo(16).rarity(Rarity.RARE)));
    public static final DeferredItem<Item> HAZMAT_FABRIC = ITEMS.registerSimpleItem("hazmat_fabric");

    public static final DeferredItem<HazmatArmorItem> HAZMAT_HELMET = armor("hazmat_helmet", ArmorItem.Type.HELMET);
    public static final DeferredItem<HazmatArmorItem> HAZMAT_CHESTPLATE = armor("hazmat_chestplate", ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<HazmatArmorItem> HAZMAT_LEGGINGS = armor("hazmat_leggings", ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<HazmatArmorItem> HAZMAT_BOOTS = armor("hazmat_boots", ArmorItem.Type.BOOTS);

    private static DeferredItem<HazmatArmorItem> armor(String name, ArmorItem.Type type) {
        return ITEMS.register(name, () -> {
            Item.Properties props = new Item.Properties().durability(type.getDurability(14));
            // the hood has a breathing filter against goo gas
            if (type == ArmorItem.Type.HELMET) props.component(com.latexoutbreak.gas.GasRegistry.FILTER.get(), com.latexoutbreak.gas.Breathing.MAX);
            return new HazmatArmorItem(HAZMAT_MATERIAL, type, props);
        });
    }

    public static void addToTab(CreativeModeTab.Output out) {
        out.accept(RESEARCH_TABLE_ITEM.get());
        for (Strain s : Strain.values()) if (s != Strain.NONE) out.accept(StrainCureItem.of(s));
        out.accept(IMMUNITY_SERUM.get());
        out.accept(HAZMAT_FABRIC.get());
        out.accept(HAZMAT_HELMET.get());
        out.accept(HAZMAT_CHESTPLATE.get());
        out.accept(HAZMAT_LEGGINGS.get());
        out.accept(HAZMAT_BOOTS.get());
    }

    public static void init(IEventBus modBus) {
        MATERIALS.register(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        Research.init(modBus);
    }

    private ResearchRegistry() { }
}
