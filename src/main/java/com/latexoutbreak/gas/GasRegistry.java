package com.latexoutbreak.gas;

import com.latexoutbreak.LatexOutbreak;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.function.Supplier;

/** Goo gas: the cloud entity and its particle, leaking pipes and tanks, masks, filters, detectors, scrubbers and fans. */
public final class GasRegistry {
    private static final String ID = LatexOutbreak.MOD_ID;
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ID);
    private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, ID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ID);
    private static final DeferredRegister<ArmorMaterial> MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, ID);
    private static final List<DeferredItem<? extends Item>> TAB = new ArrayList<>();

    /** Filter left in a mask or hazmat hood, in ticks of breathing gas (see {@link Breathing}). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> FILTER = COMPONENTS.registerComponentType("filter",
            b -> b.persistent(Codec.intRange(0, Breathing.MAX)).networkSynchronized(ByteBufCodecs.VAR_INT));

    public static final DeferredHolder<ParticleType<?>, ParticleType<ColorParticleOption>> GAS_PARTICLE = PARTICLES.register("goo_gas",
            () -> new ParticleType<ColorParticleOption>(false) {
                @Override public MapCodec<ColorParticleOption> codec() { return ColorParticleOption.codec(this); }
                @Override public StreamCodec<? super RegistryFriendlyByteBuf, ColorParticleOption> streamCodec() {
                    return ColorParticleOption.streamCodec(this);
                }
            });

    public static final DeferredHolder<EntityType<?>, EntityType<GasCloud>> GAS_CLOUD = ENTITIES.register("gas_cloud",
            () -> EntityType.Builder.<GasCloud>of(GasCloud::new, MobCategory.MISC).sized(0.5f, 0.5f).clientTrackingRange(8)
                    .updateInterval(5).fireImmune().build("gas_cloud"));

    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> GAS_MASK_MATERIAL = MATERIALS.register("gas_mask", () -> new ArmorMaterial(
            Util.make(new EnumMap<>(ArmorItem.Type.class), m -> {
                for (ArmorItem.Type t : ArmorItem.Type.values()) m.put(t, 1);
            }), 9, SoundEvents.ARMOR_EQUIP_LEATHER, () -> Ingredient.of(net.minecraft.world.item.Items.LEATHER),
            List.of(new ArmorMaterial.Layer(LatexOutbreak.id("gas_mask"))), 0f, 0f));

    public static final DeferredItem<GasMaskItem> GAS_MASK = item("gas_mask", () -> new GasMaskItem(GAS_MASK_MATERIAL,
            new Item.Properties().durability(ArmorItem.Type.HELMET.getDurability(12)).component(FILTER.get(), Breathing.MAX)));
    public static final DeferredItem<GasFilterItem> GAS_FILTER = item("gas_filter", () -> new GasFilterItem(new Item.Properties().stacksTo(16)));
    public static final DeferredItem<GasDetectorItem> GAS_DETECTOR = item("gas_detector", () -> new GasDetectorItem(new Item.Properties().stacksTo(1)));

    public static final DeferredBlock<GooPipeBlock> GOO_PIPE = block("goo_pipe", () -> new GooPipeBlock(false, metal()));
    public static final DeferredBlock<GooPipeBlock> BURST_GOO_PIPE = block("burst_goo_pipe", () -> new GooPipeBlock(true, metal()));
    public static final DeferredBlock<CrackedTankBlock> CRACKED_GOO_TANK = block("cracked_goo_tank",
            () -> new CrackedTankBlock(metal().sound(SoundType.GLASS).lightLevel(s -> 4)));
    public static final DeferredBlock<GasSensorBlock> GAS_SENSOR = block("gas_sensor", () -> new GasSensorBlock(metal()));
    public static final DeferredBlock<AirScrubberBlock> AIR_SCRUBBER = block("air_scrubber", () -> new AirScrubberBlock(metal()));
    public static final DeferredBlock<VentFanBlock> VENT_FAN = block("vent_fan", () -> new VentFanBlock(metal()
            .isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false)));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AirScrubberBlockEntity>> AIR_SCRUBBER_BE = BLOCK_ENTITIES.register("air_scrubber",
            () -> BlockEntityType.Builder.of(AirScrubberBlockEntity::new, AIR_SCRUBBER.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<VentFanBlockEntity>> VENT_FAN_BE = BLOCK_ENTITIES.register("vent_fan",
            () -> BlockEntityType.Builder.of(VentFanBlockEntity::new, VENT_FAN.get()).build(null));

    private static BlockBehaviour.Properties metal() {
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
        COMPONENTS.register(modBus);
        PARTICLES.register(modBus);
        ENTITIES.register(modBus);
        MATERIALS.register(modBus);
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ITEMS.register(modBus);
        // show how much filter is left on masks and hoods
        NeoForge.EVENT_BUS.addListener((ItemTooltipEvent e) -> {
            Integer filter = e.getItemStack().get(FILTER.get());
            if (filter == null) return;
            int pct = Math.round(filter * 100f / Breathing.MAX);
            e.getToolTip().add(1, Component.translatable("item.latexoutbreak.filter_left", pct)
                    .withStyle(pct > 25 ? ChatFormatting.AQUA : pct > 0 ? ChatFormatting.GOLD : ChatFormatting.RED));
        });
    }

    private GasRegistry() { }
}
