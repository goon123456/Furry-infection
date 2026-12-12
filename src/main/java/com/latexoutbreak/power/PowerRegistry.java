package com.latexoutbreak.power;

import com.latexoutbreak.LatexOutbreak;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Facility power: generators, breaker boxes, emergency lights, and the linker that wires everything together. */
public final class PowerRegistry {
    private static final String ID = LatexOutbreak.MOD_ID;
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ID);
    private static final List<DeferredItem<? extends Item>> TAB = new ArrayList<>();

    /** The hub a Facility Linker has picked. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GlobalPos>> LINK_HUB = COMPONENTS.registerComponentType("link_hub",
            b -> b.persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC));

    public static final DeferredItem<LinkerItem> LINKER = item("facility_linker", () -> new LinkerItem(new Item.Properties().stacksTo(1)));

    public static final DeferredBlock<GeneratorBlock> GENERATOR = block("generator",
            () -> new GeneratorBlock(false, machine().lightLevel(s -> s.getValue(GeneratorBlock.RUNNING) ? 4 : 0)));
    public static final DeferredBlock<GeneratorBlock> BACKUP_GENERATOR = block("backup_generator",
            () -> new GeneratorBlock(true, machine().lightLevel(s -> s.getValue(GeneratorBlock.RUNNING) ? 4 : 0)));
    public static final DeferredBlock<BreakerBlock> BREAKER_BOX = block("breaker_box", () -> new BreakerBlock(machine().noOcclusion()));
    public static final DeferredBlock<EmergencyLightBlock> EMERGENCY_LIGHT = block("emergency_light",
            () -> new EmergencyLightBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1f).sound(SoundType.METAL)
                    .noOcclusion().lightLevel(EmergencyLightBlock::light)));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GeneratorBlockEntity>> GENERATOR_BE = BLOCK_ENTITIES.register("generator",
            () -> BlockEntityType.Builder.of(GeneratorBlockEntity::new, GENERATOR.get(), BACKUP_GENERATOR.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BreakerBlockEntity>> BREAKER_BE = BLOCK_ENTITIES.register("breaker_box",
            () -> BlockEntityType.Builder.of(BreakerBlockEntity::new, BREAKER_BOX.get()).build(null));

    private static BlockBehaviour.Properties machine() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3f, 8f).sound(SoundType.METAL).requiresCorrectToolForDrops();
    }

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

    public static void addToTab(CreativeModeTab.Output out) {
        TAB.forEach(i -> out.accept(i.get()));
    }

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
    }

    private PowerRegistry() { }
}
