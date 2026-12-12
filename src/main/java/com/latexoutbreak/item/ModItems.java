package com.latexoutbreak.item;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.block.ModBlocks;
import com.latexoutbreak.entity.ModEntities;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import java.util.ArrayList;
import java.util.List;

public final class ModItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LatexOutbreak.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, LatexOutbreak.MOD_ID);
    private static final List<DeferredItem<? extends Item>> GROUP_ITEMS = new ArrayList<>();

    // Infection samples (one per strain), used to brew antiserum
    public static final DeferredItem<Item> DARK_GOO = register("dark_goo", () -> new GooItem(ModBlocks.DARK_GOO_PUDDLE.get(), new Item.Properties()));
    public static final DeferredItem<Item> WHITE_GOO = register("white_goo", () -> new GooItem(ModBlocks.WHITE_GOO_PUDDLE.get(), new Item.Properties()));
    public static final DeferredItem<Item> SHARK_TOOTH = register("shark_tooth", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> FOX_TAIL_TUFT = register("fox_tail_tuft", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> TIGER_CLAW = register("tiger_claw", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> DRAGON_SCALE = register("dragon_scale", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> BAT_WING_MEMBRANE = register("bat_wing_membrane", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> SNAKE_FANG = register("snake_fang", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> GOO_INK_SAC = register("goo_ink_sac", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> DEER_ANTLER = register("deer_antler", () -> new Item(new Item.Properties()));

    public static final DeferredItem<Item> DARK_GOO_CRYSTAL = register("dark_goo_crystal",
            () -> new net.minecraft.world.item.BlockItem(ModBlocks.DARK_GOO_CRYSTAL.get(), new Item.Properties()));
    public static final DeferredItem<Item> WHITE_GOO_CRYSTAL = register("white_goo_crystal",
            () -> new net.minecraft.world.item.BlockItem(ModBlocks.WHITE_GOO_CRYSTAL.get(), new Item.Properties()));

    public static final DeferredItem<Item> ANTISERUM = register("antiserum", () -> new AntiserumItem(false, new Item.Properties().stacksTo(16)));
    public static final DeferredItem<Item> PURIFIED_ANTISERUM = register("purified_antiserum",
            () -> new AntiserumItem(true, new Item.Properties().stacksTo(16).rarity(Rarity.RARE)));

    // Spawn eggs (colors match each creature's palette)
    public static final DeferredItem<Item> DARK_GOO_WOLF_SPAWN_EGG = egg("dark_goo_wolf", ModEntities.DARK_GOO_WOLF, 0x1a1822, 0xc49cff);
    public static final DeferredItem<Item> WHITE_GOO_CAT_SPAWN_EGG = egg("white_goo_cat", ModEntities.WHITE_GOO_CAT, 0xeae9f0, 0x6ee2ac);
    public static final DeferredItem<Item> GOO_SHARK_SPAWN_EGG = egg("goo_shark", ModEntities.GOO_SHARK, 0x507090, 0xe4ecf2);
    public static final DeferredItem<Item> GOO_FOX_SPAWN_EGG = egg("goo_fox", ModEntities.GOO_FOX, 0xe2762c, 0xf8e8d2);
    public static final DeferredItem<Item> GOO_TIGER_SPAWN_EGG = egg("goo_tiger", ModEntities.GOO_TIGER, 0xec8e34, 0x1a1416);
    public static final DeferredItem<Item> GOO_DRAGON_SPAWN_EGG = egg("goo_dragon", ModEntities.GOO_DRAGON, 0x368460, 0xe2d296);
    public static final DeferredItem<Item> GOO_BAT_SPAWN_EGG = egg("goo_bat", ModEntities.GOO_BAT, 0x5c4a56, 0x784656);
    public static final DeferredItem<Item> GOO_SNAKE_SPAWN_EGG = egg("goo_snake", ModEntities.GOO_SNAKE, 0x549c40, 0xe6d878);
    public static final DeferredItem<Item> GOO_SQUID_SPAWN_EGG = egg("goo_squid", ModEntities.GOO_SQUID, 0xcc5c96, 0x5aecec);
    public static final DeferredItem<Item> GOO_DEER_SPAWN_EGG = egg("goo_deer", ModEntities.GOO_DEER, 0xac7848, 0xf4e8d2);
    public static final DeferredItem<Item> LUMEN_OTTER_SPAWN_EGG = egg("lumen_otter", ModEntities.LUMEN_OTTER, 0x2e8088, 0x78ffdc);

    /** What dragons spit. Not obtainable; it only exists so the projectile has something to look like. */
    public static final DeferredItem<Item> GOO_SPIT = ITEMS.registerSimpleItem("goo_spit");

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> GROUP = TABS.register("main", () ->
            CreativeModeTab.builder()
                    .icon(() -> new ItemStack(DARK_GOO.get()))
                    .title(Component.translatable("itemGroup.latexoutbreak.main"))
                    .displayItems((ctx, entries) -> {
                        GROUP_ITEMS.forEach(i -> entries.accept(i.get()));
                        com.latexoutbreak.lab.LabRegistry.addToTab(entries);
                        com.latexoutbreak.research.ResearchRegistry.addToTab(entries);
                        com.latexoutbreak.facility.FacilityRegistry.addToTab(entries);
                        com.latexoutbreak.security.SecurityRegistry.addToTab(entries);
                        com.latexoutbreak.gas.GasRegistry.addToTab(entries);
                        com.latexoutbreak.power.PowerRegistry.addToTab(entries);
                    })
                    .build());

    private static DeferredItem<Item> register(String name, Supplier<Item> item) {
        DeferredItem<Item> holder = ITEMS.register(name, item);
        GROUP_ITEMS.add(holder);
        return holder;
    }

    private static DeferredItem<Item> egg(String mob, Supplier<? extends EntityType<? extends Mob>> type, int primary, int secondary) {
        return register(mob + "_spawn_egg", () -> new DeferredSpawnEggItem(type, primary, secondary, new Item.Properties()));
    }

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        TABS.register(modBus);
    }

    private ModItems() { }
}
