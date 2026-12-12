package com.latexoutbreak.worldgen;

import com.latexoutbreak.LatexOutbreak;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * World generation features. Where they generate is data-driven: see data/latexoutbreak/worldgen/ and
 * data/latexoutbreak/neoforge/biome_modifier/goo_nests.json.
 */
public final class ModFeatures {
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, LatexOutbreak.MOD_ID);

    public static final DeferredHolder<Feature<?>, GooNestFeature> GOO_NEST = FEATURES.register("goo_nest", GooNestFeature::new);

    public static void init(IEventBus modBus) {
        FEATURES.register(modBus);
    }

    private ModFeatures() { }
}
