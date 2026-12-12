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
