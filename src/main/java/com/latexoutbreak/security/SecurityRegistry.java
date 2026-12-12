package com.latexoutbreak.security;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.facility.KeycardItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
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

/** Security systems: keycard levels, card readers, keypads, cameras, monitors and lockdown alarms. */
public final class SecurityRegistry {
    private static final String ID = LatexOutbreak.MOD_ID;
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    private static final List<DeferredItem<? extends Item>> TAB = new ArrayList<>();

    public static final DeferredItem<KeycardItem> KEYCARD_AMBER = item("keycard_amber",
            () -> new KeycardItem(Clearance.AMBER, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<KeycardItem> KEYCARD_RED = item("keycard_red",
            () -> new KeycardItem(Clearance.RED, new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));

    public static final DeferredBlock<CardReaderBlock> CARD_READER = block("card_reader", () -> new CardReaderBlock(device()));
    public static final DeferredBlock<KeypadBlock> KEYPAD = block("keypad", () -> new KeypadBlock(device()));
    public static final DeferredBlock<CameraBlock> SECURITY_CAMERA = block("security_camera", () -> new CameraBlock(device()));
    public static final DeferredBlock<MonitorBlock> SECURITY_MONITOR = block("security_monitor",
            () -> new MonitorBlock(device().lightLevel(s -> 5)));
    public static final DeferredBlock<AlarmBlock> LOCKDOWN_ALARM = block("lockdown_alarm",
            () -> new AlarmBlock(device().lightLevel(AlarmBlock::light)));
    public static final DeferredBlock<ConsoleBlock> SECURITY_CONSOLE = block("security_console",
            () -> new ConsoleBlock(device().lightLevel(s -> s.getValue(ConsoleBlock.OFFLINE) ? 0 : 6)));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<KeypadBlockEntity>> KEYPAD_BE = BLOCK_ENTITIES.register("keypad",
            () -> BlockEntityType.Builder.of(KeypadBlockEntity::new, KEYPAD.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CameraBlockEntity>> CAMERA_BE = BLOCK_ENTITIES.register("security_camera",
            () -> BlockEntityType.Builder.of(CameraBlockEntity::new, SECURITY_CAMERA.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AlarmBlockEntity>> ALARM_BE = BLOCK_ENTITIES.register("lockdown_alarm",
            () -> BlockEntityType.Builder.of(AlarmBlockEntity::new, LOCKDOWN_ALARM.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ConsoleBlockEntity>> CONSOLE_BE = BLOCK_ENTITIES.register("security_console",
            () -> BlockEntityType.Builder.of(ConsoleBlockEntity::new, SECURITY_CONSOLE.get()).build(null));

    private static BlockBehaviour.Properties device() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2f, 6f).sound(SoundType.METAL).noOcclusion()
                .requiresCorrectToolForDrops();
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
    }

    private SecurityRegistry() { }
}
