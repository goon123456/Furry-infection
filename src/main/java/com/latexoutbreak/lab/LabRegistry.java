package com.latexoutbreak.lab;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.infection.Strain;
import com.mojang.serialization.Codec;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.world.level.block.DispenserBlock;

/** Registration for everything in the lab: blocks, block entities, items, the cage, darts and the knockout effect. */
public final class LabRegistry {
    private static final String ID = LatexOutbreak.MOD_ID;
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ID);
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, ID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(net.minecraft.core.registries.Registries.DATA_COMPONENT_TYPE, ID);

    // ---- data components ----
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Strain>> STRAIN = COMPONENTS.registerComponentType("strain",
            b -> b.persistent(Codec.STRING.xmap(Strain::byId, Strain::id))
                    .networkSynchronized(ByteBufCodecs.STRING_UTF8.map(Strain::byId, Strain::id)));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SyringeContents>> SYRINGE = COMPONENTS.registerComponentType("syringe",
            b -> b.persistent(SyringeContents.CODEC).networkSynchronized(SyringeContents.STREAM_CODEC));

    // ---- effects ----
    public static final DeferredHolder<MobEffect, KnockedOutEffect> KNOCKED_OUT = EFFECTS.register("knocked_out", KnockedOutEffect::new);

    // ---- blocks ----
    public static final DeferredBlock<CryoChamberBlock> CRYO_CHAMBER = BLOCKS.register("cryo_chamber", () -> new CryoChamberBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(4f, 8f).requiresCorrectToolForDrops()
                    .sound(SoundType.METAL).noOcclusion().pushReaction(PushReaction.BLOCK).lightLevel(s -> 7)));
    public static final DeferredBlock<CentrifugeBlock> CENTRIFUGE = BLOCKS.register("centrifuge", () -> new CentrifugeBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).strength(2.5f, 6f).sound(SoundType.METAL).noOcclusion()));
    public static final DeferredBlock<VialRackBlock> VIAL_RACK = BLOCKS.register("vial_rack", () -> new VialRackBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1f).sound(SoundType.WOOD).noOcclusion()));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CryoChamberBlockEntity>> CRYO_CHAMBER_BE = BLOCK_ENTITIES.register("cryo_chamber",
            () -> BlockEntityType.Builder.of(CryoChamberBlockEntity::new, CRYO_CHAMBER.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CentrifugeBlockEntity>> CENTRIFUGE_BE = BLOCK_ENTITIES.register("centrifuge",
            () -> BlockEntityType.Builder.of(CentrifugeBlockEntity::new, CENTRIFUGE.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<VialRackBlockEntity>> VIAL_RACK_BE = BLOCK_ENTITIES.register("vial_rack",
            () -> BlockEntityType.Builder.of(VialRackBlockEntity::new, VIAL_RACK.get()).build(null));

    // ---- entities ----
    public static final DeferredHolder<EntityType<?>, EntityType<CageEntity>> CAGE = ENTITIES.register("cage",
            () -> EntityType.Builder.<CageEntity>of(CageEntity::new, MobCategory.MISC).sized(1.3f, 2.4f)
                    .clientTrackingRange(10).build("cage"));
    public static final DeferredHolder<EntityType<?>, EntityType<TrapDartEntity>> TRAP_DART = ENTITIES.register("trap_dart",
            () -> EntityType.Builder.<TrapDartEntity>of(TrapDartEntity::new, MobCategory.MISC).sized(0.25f, 0.25f)
                    .clientTrackingRange(6).updateInterval(5).build("trap_dart"));

    // ---- items ----
    public static final DeferredItem<Item> CRYO_CHAMBER_ITEM = ITEMS.register("cryo_chamber",
            () -> new GeoBlockItem(CRYO_CHAMBER.get(), new Item.Properties()));
    public static final DeferredItem<Item> CENTRIFUGE_ITEM = ITEMS.register("centrifuge",
            () -> new GeoBlockItem(CENTRIFUGE.get(), new Item.Properties()));
    public static final DeferredItem<net.minecraft.world.item.BlockItem> VIAL_RACK_ITEM = ITEMS.registerSimpleBlockItem(VIAL_RACK);
    public static final DeferredItem<Item> EMPTY_VIAL = ITEMS.registerSimpleItem("empty_vial");
    public static final DeferredItem<SerumVialItem> SERUM_VIAL = ITEMS.register("serum_vial",
            () -> new SerumVialItem(new Item.Properties().stacksTo(16)));
    public static final DeferredItem<SyringeItem> SYRINGE_ITEM = ITEMS.register("syringe",
            () -> new SyringeItem(new Item.Properties().stacksTo(1).component(SYRINGE.get(), SyringeContents.EMPTY)));
    public static final DeferredItem<TrapDartItem> TRAP_DART_ITEM = ITEMS.register("trap_dart",
            () -> new TrapDartItem(new Item.Properties().stacksTo(32)));
    public static final DeferredItem<DartPistolItem> DART_PISTOL = ITEMS.register("dart_pistol",
            () -> new DartPistolItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<CageItem> CAGE_ITEM = ITEMS.register("cage", () -> new CageItem(new Item.Properties().stacksTo(4)));
    public static final DeferredItem<Item> ANTISERUM_BASE = ITEMS.registerSimpleItem("antiserum_base", new Item.Properties().stacksTo(16));
    public static final DeferredItem<Item> PURIFIED_ANTISERUM_BASE = ITEMS.registerSimpleItem("purified_antiserum_base", new Item.Properties().stacksTo(16));

    public static ItemStack serumVial(Strain strain) {
        ItemStack stack = new ItemStack(SERUM_VIAL.get());
        stack.set(STRAIN.get(), strain);
        return stack;
    }

    /** Lab items for the creative tab, one serum vial per strain. */
    public static void addToTab(CreativeModeTab.Output out) {
        out.accept(CRYO_CHAMBER_ITEM.get());
        out.accept(CENTRIFUGE_ITEM.get());
        out.accept(VIAL_RACK_ITEM.get());
        out.accept(CAGE_ITEM.get());
        out.accept(DART_PISTOL.get());
        out.accept(TRAP_DART_ITEM.get());
        out.accept(SYRINGE_ITEM.get());
        out.accept(EMPTY_VIAL.get());
        for (Strain s : Strain.values()) if (s != Strain.NONE) out.accept(serumVial(s));
        out.accept(ANTISERUM_BASE.get());
        out.accept(PURIFIED_ANTISERUM_BASE.get());
    }

    public static void init(IEventBus modBus) {
        COMPONENTS.register(modBus);
        EFFECTS.register(modBus);
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ENTITIES.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(() -> DispenserBlock.registerProjectileBehavior(TRAP_DART_ITEM.get())));
        Capture.init(modBus);
    }

    private LabRegistry() { }
}
