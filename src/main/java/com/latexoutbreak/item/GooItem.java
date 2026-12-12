package com.latexoutbreak.item;

import net.minecraft.block.Block;
import net.minecraft.item.BlockItem;

/** A handful of goo. Places a puddle, but is named as an item ("Dark Goo"), not as the puddle block. */
public class GooItem extends BlockItem {
    public GooItem(Block block, Settings settings) {
        super(block, settings);
    }

    @Override
    public String getTranslationKey() {
        return getOrCreateTranslationKey();
    }
}
