package com.latexoutbreak.facility;

import com.latexoutbreak.LatexOutbreak;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Building blocks for labs: walls, floors, lights, doors, sprayers, vents and furniture. */
public final class FacilityRegistry {
    private static final String ID = LatexOutbreak.MOD_ID;
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, ID);
    private static final List<DeferredItem<? extends Item>> TAB = new ArrayList<>();

    // ---- effect -------------------------------------------------------------------------------
    /** From a decontamination sprayer: infection doesn't grow and puddles can't infect you. */
    public static final DeferredHolder<MobEffect, MobEffect> DECONTAMINATED = EFFECTS.register("decontaminated",
            () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x7fe4ff) { });

    // ---- walls and floors ---------------------------------------------------------------------
    public static final DeferredBlock<Block> LAB_TILES = block("lab_tiles", () -> new Block(stone(MapColor.SNOW)));
    public static final DeferredBlock<Block> CRACKED_LAB_TILES = block("cracked_lab_tiles", () -> new Block(stone(MapColor.SNOW)));
    public static final DeferredBlock<StairBlock> LAB_TILE_STAIRS = block("lab_tile_stairs",
            () -> new StairBlock(LAB_TILES.get().defaultBlockState(), stone(MapColor.SNOW)));
    public static final DeferredBlock<SlabBlock> LAB_TILE_SLAB = block("lab_tile_slab", () -> new SlabBlock(stone(MapColor.SNOW)));
    public static final DeferredBlock<Block> LAB_FLOOR = block("lab_floor", () -> new Block(stone(MapColor.COLOR_LIGHT_GRAY)));
    public static final DeferredBlock<SlabBlock> LAB_FLOOR_SLAB = block("lab_floor_slab", () -> new SlabBlock(stone(MapColor.COLOR_LIGHT_GRAY)));
    public static final DeferredBlock<Block> METAL_PANEL = block("metal_panel", () -> new Block(metal(MapColor.COLOR_GRAY)));
    public static final DeferredBlock<StairBlock> METAL_PANEL_STAIRS = block("metal_panel_stairs",
            () -> new StairBlock(METAL_PANEL.get().defaultBlockState(), metal(MapColor.COLOR_GRAY)));
    public static final DeferredBlock<SlabBlock> METAL_PANEL_SLAB = block("metal_panel_slab", () -> new SlabBlock(metal(MapColor.COLOR_GRAY)));
    public static final DeferredBlock<Block> METAL_GRATE = block("metal_grate", () -> new TransparentBlock(metal(MapColor.COLOR_GRAY)
            .noOcclusion().isValidSpawn((s, l, p, t) -> false).isRedstoneConductor((s, l, p) -> false)
            .isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false)));
    public static final DeferredBlock<Block> CAUTION_BLOCK = block("caution_block", () -> new Block(stone(MapColor.COLOR_YELLOW)));
    public static final DeferredBlock<Block> REINFORCED_GLASS = block("reinforced_glass", () -> new TransparentBlock(glass()));
    public static final DeferredBlock<IronBarsBlock> REINFORCED_GLASS_PANE = block("reinforced_glass_pane", () -> new IronBarsBlock(glass()));
    public static final DeferredBlock<GooCoveredBlock> GOO_COVERED_TILES = block("goo_covered_tiles",
            () -> new GooCoveredBlock(ParticleTypes.DRIPPING_OBSIDIAN_TEAR, sticky(MapColor.COLOR_BLACK)));
    public static final DeferredBlock<GooCoveredBlock> GOO_COVERED_PANEL = block("goo_covered_panel",
            () -> new GooCoveredBlock(ParticleTypes.DRIPPING_OBSIDIAN_TEAR, sticky(MapColor.COLOR_BLACK)));

    // ---- lights -------------------------------------------------------------------------------
    public static final DeferredBlock<LabLightBlock> LAB_LIGHT_WHITE = light("white", MapColor.SNOW);
    public static final DeferredBlock<LabLightBlock> LAB_LIGHT_CYAN = light("cyan", MapColor.COLOR_CYAN);
    public static final DeferredBlock<LabLightBlock> LAB_LIGHT_RED = light("red", MapColor.COLOR_RED);
    public static final DeferredBlock<LabLightBlock> LAB_LIGHT_AMBER = light("amber", MapColor.COLOR_ORANGE);

    // ---- doors, airlocks and vents ------------------------------------------------------------
    public static final DeferredBlock<SlidingDoorBlock> LAB_DOOR = block("lab_door", () -> new SlidingDoorBlock(false, door()));
    public static final DeferredBlock<SlidingDoorBlock> SECURITY_DOOR = block("security_door", () -> new SlidingDoorBlock(true, door()));
    public static final DeferredBlock<BigDoorBlock> LARGE_LAB_DOOR = bigDoor(BigDoorType.DOUBLE, false);
    public static final DeferredBlock<BigDoorBlock> LARGE_SECURITY_DOOR = bigDoor(BigDoorType.DOUBLE, true);
    public static final DeferredBlock<BigDoorBlock> BULKHEAD_DOOR = bigDoor(BigDoorType.BULKHEAD, false);
    public static final DeferredBlock<BigDoorBlock> SECURE_BULKHEAD_DOOR = bigDoor(BigDoorType.BULKHEAD, true);
    public static final DeferredBlock<BigDoorBlock> BLAST_DOOR = bigDoor(BigDoorType.BLAST, false);
    public static final DeferredBlock<BigDoorBlock> SECURE_BLAST_DOOR = bigDoor(BigDoorType.BLAST, true);
    public static final DeferredBlock<BigDoorBlock> SHUTTER_DOOR = bigDoor(BigDoorType.SHUTTER, false);
    public static final DeferredBlock<BigDoorBlock> SECURE_SHUTTER_DOOR = bigDoor(BigDoorType.SHUTTER, true);
    public static final DeferredBlock<BigDoorBlock> IRIS_DOOR = bigDoor(BigDoorType.IRIS, false);
    public static final DeferredBlock<BigDoorBlock> SECURE_IRIS_DOOR = bigDoor(BigDoorType.IRIS, true);
    public static final DeferredBlock<BigDoorBlock> JAW_DOOR = bigDoor(BigDoorType.JAW, false);
    public static final DeferredBlock<BigDoorBlock> SECURE_JAW_DOOR = bigDoor(BigDoorType.JAW, true);
    public static final DeferredBlock<BigDoorBlock> VAULT_DOOR = bigDoor(BigDoorType.VAULT, false);
    public static final DeferredBlock<BigDoorBlock> SECURE_VAULT_DOOR = bigDoor(BigDoorType.VAULT, true);
    public static final DeferredBlock<BigDoorBlock> CONTAINMENT_CELL_DOOR = bigDoor(BigDoorType.CELL, false);
    public static final DeferredBlock<BigDoorBlock> SECURE_CONTAINMENT_CELL_DOOR = bigDoor(BigDoorType.CELL, true);
    public static final DeferredBlock<BigDoorBlock> AIRLOCK_DOOR = bigDoor(BigDoorType.AIRLOCK, false);
    public static final DeferredBlock<BigDoorBlock> SECURE_AIRLOCK_DOOR = bigDoor(BigDoorType.AIRLOCK, true);
    public static final DeferredBlock<BigDoorBlock> ELEVATOR_DOOR = bigDoor(BigDoorType.ELEVATOR, false);
    public static final DeferredBlock<HatchBlock> FLOOR_HATCH = block("floor_hatch", () -> new HatchBlock(door().strength(5f, 30f)));
    public static final DeferredBlock<RevolvingDoorBlock> REVOLVING_DOOR = block("revolving_door", () -> new RevolvingDoorBlock(door().strength(4f, 8f)));
    public static final DeferredItem<KeycardItem> KEYCARD = item("keycard", () -> new KeycardItem(com.latexoutbreak.security.Clearance.GREEN, new Item.Properties().stacksTo(1)));
    public static final DeferredBlock<DeconSprayerBlock> DECON_SPRAYER = block("decon_sprayer", () -> new DeconSprayerBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2f, 6f).sound(SoundType.METAL).noOcclusion()
                    .requiresCorrectToolForDrops()));
    public static final DeferredBlock<VentBlock> VENT = block("vent", () -> new VentBlock(metal(MapColor.COLOR_GRAY)
            .noOcclusion().isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false)
            .isValidSpawn((s, l, p, t) -> false).isRedstoneConductor((s, l, p) -> false)));

    // ---- furniture ----------------------------------------------------------------------------
    public static final DeferredBlock<FurnitureBlock> LAB_DESK = block("lab_desk", () -> new FurnitureBlock(Shapes.or(
            Block.box(0, 13, 0, 16, 16, 16), Block.box(0, 0, 1, 2, 13, 15), Block.box(14, 0, 1, 16, 13, 15),
            Block.box(2, 4, 14, 14, 13, 15)), furniture(MapColor.SNOW)));
    public static final DeferredBlock<ComputerBlock> LAB_COMPUTER = block("lab_computer",
            () -> new ComputerBlock(furniture(MapColor.COLOR_GRAY).lightLevel(s -> 6)));
    public static final DeferredBlock<LockerBlock> LAB_LOCKER = block("lab_locker", () -> new LockerBlock(furniture(MapColor.COLOR_GRAY)));
    public static final DeferredBlock<FurnitureBlock> LAB_SHELF = block("lab_shelf",
            () -> new FurnitureBlock(Block.box(0, 0, 8, 16, 16, 16), furniture(MapColor.SNOW)));
    public static final DeferredBlock<WallPlateBlock> HAZARD_SIGN = block("hazard_sign",
            () -> new WallPlateBlock(plate().mapColor(MapColor.COLOR_YELLOW)));
    public static final DeferredBlock<WallPlateBlock> EXIT_SIGN = block("exit_sign",
            () -> new WallPlateBlock(plate().mapColor(MapColor.COLOR_GREEN).lightLevel(s -> 8)));

    // ---- block entities -----------------------------------------------------------------------
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SlidingDoorBlockEntity>> SLIDING_DOOR_BE = BLOCK_ENTITIES.register("sliding_door",
            () -> BlockEntityType.Builder.of(SlidingDoorBlockEntity::new, LAB_DOOR.get(), SECURITY_DOOR.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BigDoorBlockEntity>> BIG_DOOR_BE = BLOCK_ENTITIES.register("big_door",
            () -> BlockEntityType.Builder.of(BigDoorBlockEntity::new, LARGE_LAB_DOOR.get(), LARGE_SECURITY_DOOR.get(), BULKHEAD_DOOR.get(),
                    SECURE_BULKHEAD_DOOR.get(), BLAST_DOOR.get(), SECURE_BLAST_DOOR.get(), SHUTTER_DOOR.get(), SECURE_SHUTTER_DOOR.get(),
                    IRIS_DOOR.get(), SECURE_IRIS_DOOR.get(), JAW_DOOR.get(), SECURE_JAW_DOOR.get(), VAULT_DOOR.get(), SECURE_VAULT_DOOR.get(),
                    CONTAINMENT_CELL_DOOR.get(), SECURE_CONTAINMENT_CELL_DOOR.get(), AIRLOCK_DOOR.get(), SECURE_AIRLOCK_DOOR.get(),
                    ELEVATOR_DOOR.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HatchBlockEntity>> HATCH_BE = BLOCK_ENTITIES.register("floor_hatch",
            () -> BlockEntityType.Builder.of(HatchBlockEntity::new, FLOOR_HATCH.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RevolvingDoorBlockEntity>> REVOLVING_DOOR_BE = BLOCK_ENTITIES.register("revolving_door",
            () -> BlockEntityType.Builder.of(RevolvingDoorBlockEntity::new, REVOLVING_DOOR.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DeconSprayerBlockEntity>> DECON_SPRAYER_BE = BLOCK_ENTITIES.register("decon_sprayer",
            () -> BlockEntityType.Builder.of(DeconSprayerBlockEntity::new, DECON_SPRAYER.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LockerBlockEntity>> LOCKER_BE = BLOCK_ENTITIES.register("locker",
            () -> BlockEntityType.Builder.of(LockerBlockEntity::new, LAB_LOCKER.get()).build(null));

    // ---- helpers ------------------------------------------------------------------------------

    private static <B extends Block> DeferredBlock<B> block(String name, Supplier<B> factory) {
        DeferredBlock<B> block = BLOCKS.register(name, factory);
        TAB.add(ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties())));
        return block;
    }

    private static <I extends Item> DeferredItem<I> item(String name, Supplier<I> factory) {
        DeferredItem<I> item = ITEMS.register(name, factory);
        TAB.add(item);
        return item;
    }

    private static DeferredBlock<BigDoorBlock> bigDoor(BigDoorType type, boolean secure) {
        float resistance = switch (type) {
            case BLAST -> 1200f;
            case VAULT -> 600f;
            case BULKHEAD, AIRLOCK -> 60f;
            case CELL, IRIS -> 30f;
            default -> 8f;
        };
        float hardness = type == BigDoorType.BLAST || type == BigDoorType.VAULT ? 25f : 6f;
        return block(type.id(secure), () -> new BigDoorBlock(type, secure, door().strength(hardness, resistance)));
    }

    private static DeferredBlock<LabLightBlock> light(String color, MapColor map) {
        return block("lab_light_" + color, () -> new LabLightBlock(BlockBehaviour.Properties.of().mapColor(map).strength(0.3f)
                .sound(SoundType.GLASS).noOcclusion().lightLevel(LabLightBlock::light)));
    }

    private static BlockBehaviour.Properties stone(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(1.5f, 6f).sound(SoundType.STONE).requiresCorrectToolForDrops();
    }

    private static BlockBehaviour.Properties metal(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(3f, 6f).sound(SoundType.METAL).requiresCorrectToolForDrops();
    }

    private static BlockBehaviour.Properties sticky(MapColor color) {
        return stone(color).sound(SoundType.HONEY_BLOCK).speedFactor(0.5f).jumpFactor(0.6f);
    }

    private static BlockBehaviour.Properties glass() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.NONE).strength(1.5f, 8f).sound(SoundType.GLASS).noOcclusion()
                .isValidSpawn((s, l, p, t) -> false).isRedstoneConductor((s, l, p) -> false)
                .isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false);
    }

    private static BlockBehaviour.Properties door() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5f, 8f).sound(SoundType.METAL).noOcclusion()
                .requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK);
    }

    private static BlockBehaviour.Properties furniture(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(2f, 6f).sound(SoundType.METAL).noOcclusion();
    }

    private static BlockBehaviour.Properties plate() {
        return BlockBehaviour.Properties.of().strength(0.8f).sound(SoundType.METAL).noOcclusion().noCollission();
    }

    public static void addToTab(CreativeModeTab.Output out) {
        TAB.forEach(i -> out.accept(i.get()));
    }

    public static void init(IEventBus modBus) {
        EFFECTS.register(modBus);
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ITEMS.register(modBus);
    }

    private FacilityRegistry() { }
}
