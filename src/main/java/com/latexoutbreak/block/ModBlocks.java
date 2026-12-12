package com.latexoutbreak.block;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.infection.Strain;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(LatexOutbreak.MOD_ID);

    public static final DeferredBlock<GooPuddleBlock> DARK_GOO_PUDDLE =
            BLOCKS.register("dark_goo_puddle", () -> new GooPuddleBlock(Strain.DARK, puddle(MapColor.COLOR_BLACK)));
    public static final DeferredBlock<GooPuddleBlock> WHITE_GOO_PUDDLE =
            BLOCKS.register("white_goo_puddle", () -> new GooPuddleBlock(Strain.WHITE, puddle(MapColor.SNOW)));

    public static final DeferredBlock<GooCrystalBlock> DARK_GOO_CRYSTAL =
            BLOCKS.register("dark_goo_crystal", () -> new GooCrystalBlock(Strain.DARK, crystal(MapColor.COLOR_PURPLE)));
    public static final DeferredBlock<GooCrystalBlock> WHITE_GOO_CRYSTAL =
            BLOCKS.register("white_goo_crystal", () -> new GooCrystalBlock(Strain.WHITE, crystal(MapColor.SNOW)));

    private static BlockBehaviour.Properties crystal(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).noOcclusion().strength(1.5f).requiresCorrectToolForDrops()
                .sound(SoundType.AMETHYST_CLUSTER).lightLevel(GooCrystalBlock::light).pushReaction(PushReaction.DESTROY);
    }

    public static GooCrystalBlock crystalFor(Strain strain) {
        return strain == Strain.WHITE ? WHITE_GOO_CRYSTAL.get() : DARK_GOO_CRYSTAL.get();
    }

    private static BlockBehaviour.Properties puddle(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).noCollission().instabreak().randomTicks()
                .sound(SoundType.HONEY_BLOCK).noOcclusion().replaceable().pushReaction(PushReaction.DESTROY);
    }

    public static Block puddleFor(Strain strain) {
        return strain == Strain.WHITE ? WHITE_GOO_PUDDLE.get() : DARK_GOO_PUDDLE.get();
    }

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
    }

    private ModBlocks() { }
}
