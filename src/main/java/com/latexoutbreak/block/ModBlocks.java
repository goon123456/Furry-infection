package com.latexoutbreak.block;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.infection.Strain;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.MapColor;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.BlockSoundGroup;

public final class ModBlocks {
    public static final GooPuddleBlock DARK_GOO_PUDDLE = register("dark_goo_puddle", new GooPuddleBlock(Strain.DARK, puddle(MapColor.BLACK)));
    public static final GooPuddleBlock WHITE_GOO_PUDDLE = register("white_goo_puddle", new GooPuddleBlock(Strain.WHITE, puddle(MapColor.WHITE)));

    private static AbstractBlock.Settings puddle(MapColor color) {
        return AbstractBlock.Settings.create().mapColor(color).noCollision().breakInstantly().ticksRandomly()
                .sounds(BlockSoundGroup.HONEY).nonOpaque().replaceable().pistonBehavior(PistonBehavior.DESTROY);
    }

    private static <T extends Block> T register(String name, T block) {
        return Registry.register(Registries.BLOCK, LatexOutbreak.id(name), block);
    }

    public static Block puddleFor(Strain strain) {
        return strain == Strain.WHITE ? WHITE_GOO_PUDDLE : DARK_GOO_PUDDLE;
    }

    public static void init() { }

    private ModBlocks() { }
}
