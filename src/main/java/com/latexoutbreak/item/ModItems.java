package com.latexoutbreak.item;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.block.ModBlocks;
import com.latexoutbreak.entity.ModEntities;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.Text;
import net.minecraft.util.Rarity;

import java.util.ArrayList;
import java.util.List;

public final class ModItems {
    private static final List<Item> GROUP_ITEMS = new ArrayList<>();

    // Infection samples (one per strain), used to brew antiserum
    public static final Item DARK_GOO = register("dark_goo", new GooItem(ModBlocks.DARK_GOO_PUDDLE, new Item.Settings()));
    public static final Item WHITE_GOO = register("white_goo", new GooItem(ModBlocks.WHITE_GOO_PUDDLE, new Item.Settings()));
    public static final Item SHARK_TOOTH = register("shark_tooth", new Item(new Item.Settings()));
    public static final Item FOX_TAIL_TUFT = register("fox_tail_tuft", new Item(new Item.Settings()));
    public static final Item TIGER_CLAW = register("tiger_claw", new Item(new Item.Settings()));
    public static final Item DRAGON_SCALE = register("dragon_scale", new Item(new Item.Settings()));
    public static final Item BAT_WING_MEMBRANE = register("bat_wing_membrane", new Item(new Item.Settings()));
    public static final Item SNAKE_FANG = register("snake_fang", new Item(new Item.Settings()));
    public static final Item GOO_INK_SAC = register("goo_ink_sac", new Item(new Item.Settings()));
    public static final Item DEER_ANTLER = register("deer_antler", new Item(new Item.Settings()));

    public static final Item ANTISERUM = register("antiserum", new AntiserumItem(false, new Item.Settings().maxCount(16)));
    public static final Item PURIFIED_ANTISERUM = register("purified_antiserum",
            new AntiserumItem(true, new Item.Settings().maxCount(16).rarity(Rarity.RARE)));

    // Spawn eggs (colors match each creature's palette)
    public static final Item DARK_GOO_WOLF_SPAWN_EGG = egg("dark_goo_wolf", ModEntities.DARK_GOO_WOLF, 0x1a1822, 0xc49cff);
    public static final Item WHITE_GOO_CAT_SPAWN_EGG = egg("white_goo_cat", ModEntities.WHITE_GOO_CAT, 0xeae9f0, 0x6ee2ac);
    public static final Item GOO_SHARK_SPAWN_EGG = egg("goo_shark", ModEntities.GOO_SHARK, 0x507090, 0xe4ecf2);
    public static final Item GOO_FOX_SPAWN_EGG = egg("goo_fox", ModEntities.GOO_FOX, 0xe2762c, 0xf8e8d2);
    public static final Item GOO_TIGER_SPAWN_EGG = egg("goo_tiger", ModEntities.GOO_TIGER, 0xec8e34, 0x1a1416);
    public static final Item GOO_DRAGON_SPAWN_EGG = egg("goo_dragon", ModEntities.GOO_DRAGON, 0x368460, 0xe2d296);
    public static final Item GOO_BAT_SPAWN_EGG = egg("goo_bat", ModEntities.GOO_BAT, 0x5c4a56, 0x784656);
    public static final Item GOO_SNAKE_SPAWN_EGG = egg("goo_snake", ModEntities.GOO_SNAKE, 0x549c40, 0xe6d878);
    public static final Item GOO_SQUID_SPAWN_EGG = egg("goo_squid", ModEntities.GOO_SQUID, 0xcc5c96, 0x5aecec);
    public static final Item GOO_DEER_SPAWN_EGG = egg("goo_deer", ModEntities.GOO_DEER, 0xac7848, 0xf4e8d2);

    /** What dragons spit. Not obtainable; it only exists so the projectile has something to look like. */
    public static final Item GOO_SPIT = Registry.register(Registries.ITEM, LatexOutbreak.id("goo_spit"), new Item(new Item.Settings()));

    public static final ItemGroup GROUP = Registry.register(Registries.ITEM_GROUP, LatexOutbreak.id("main"),
            FabricItemGroup.builder()
                    .icon(() -> new ItemStack(DARK_GOO))
                    .displayName(Text.translatable("itemGroup.latexoutbreak.main"))
                    .entries((ctx, entries) -> GROUP_ITEMS.forEach(entries::add))
                    .build());

    private static Item register(String name, Item item) {
        GROUP_ITEMS.add(item);
        return Registry.register(Registries.ITEM, LatexOutbreak.id(name), item);
    }

    private static Item egg(String mob, EntityType<? extends MobEntity> type, int primary, int secondary) {
        return register(mob + "_spawn_egg", new SpawnEggItem(type, primary, secondary, new Item.Settings()));
    }

    public static void init() { }

    private ModItems() { }
}
