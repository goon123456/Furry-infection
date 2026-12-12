package com.latexoutbreak.item;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.block.ModBlocks;
import com.latexoutbreak.entity.ModEntities;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.Text;
import net.minecraft.util.Rarity;

public final class ModItems {
    public static final Item DARK_GOO = register("dark_goo", new GooItem(ModBlocks.DARK_GOO_PUDDLE, new Item.Settings()));
    public static final Item WHITE_GOO = register("white_goo", new GooItem(ModBlocks.WHITE_GOO_PUDDLE, new Item.Settings()));
    public static final Item SHARK_TOOTH = register("shark_tooth", new Item(new Item.Settings()));
    public static final Item ANTISERUM = register("antiserum", new AntiserumItem(false, new Item.Settings().maxCount(16)));
    public static final Item PURIFIED_ANTISERUM = register("purified_antiserum",
            new AntiserumItem(true, new Item.Settings().maxCount(16).rarity(Rarity.RARE)));

    public static final Item DARK_GOO_WOLF_SPAWN_EGG = register("dark_goo_wolf_spawn_egg",
            new SpawnEggItem(ModEntities.DARK_GOO_WOLF, 0x1a1a24, 0x6a3fd0, new Item.Settings()));
    public static final Item WHITE_GOO_CAT_SPAWN_EGG = register("white_goo_cat_spawn_egg",
            new SpawnEggItem(ModEntities.WHITE_GOO_CAT, 0xeeeef2, 0xb7a6e0, new Item.Settings()));
    public static final Item GOO_SHARK_SPAWN_EGG = register("goo_shark_spawn_egg",
            new SpawnEggItem(ModEntities.GOO_SHARK, 0x4f6f8f, 0xdfe8ef, new Item.Settings()));

    public static final ItemGroup GROUP = Registry.register(Registries.ITEM_GROUP, LatexOutbreak.id("main"),
            FabricItemGroup.builder()
                    .icon(() -> new ItemStack(DARK_GOO))
                    .displayName(Text.translatable("itemGroup.latexoutbreak.main"))
                    .entries((ctx, entries) -> {
                        entries.add(DARK_GOO);
                        entries.add(WHITE_GOO);
                        entries.add(SHARK_TOOTH);
                        entries.add(ANTISERUM);
                        entries.add(PURIFIED_ANTISERUM);
                        entries.add(DARK_GOO_WOLF_SPAWN_EGG);
                        entries.add(WHITE_GOO_CAT_SPAWN_EGG);
                        entries.add(GOO_SHARK_SPAWN_EGG);
                    })
                    .build());

    private static Item register(String name, Item item) {
        return Registry.register(Registries.ITEM, LatexOutbreak.id(name), item);
    }

    public static void init() { }

    private ModItems() { }
}
