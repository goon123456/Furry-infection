package com.latexoutbreak.item;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;

/** A handful of goo. Places a puddle, but is named as an item ("Dark Goo"), not as the puddle block. */
public class GooItem extends BlockItem {
    public GooItem(Block block, Properties settings) {
        super(block, settings);
    }

    @Override
    public String getDescriptionId() {
        return getOrCreateDescriptionId();
    }
}
