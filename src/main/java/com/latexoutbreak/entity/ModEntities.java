package com.latexoutbreak.entity;

import com.latexoutbreak.LatexOutbreak;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.SpawnLocationTypes;
import net.minecraft.entity.SpawnRestriction;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.world.Heightmap;

public final class ModEntities {
    public static final EntityType<DarkGooWolfEntity> DARK_GOO_WOLF = register("dark_goo_wolf",
            EntityType.Builder.create(DarkGooWolfEntity::new, SpawnGroup.MONSTER).dimensions(0.6f, 1.95f).eyeHeight(1.74f).maxTrackingRange(8));
    public static final EntityType<WhiteGooCatEntity> WHITE_GOO_CAT = register("white_goo_cat",
            EntityType.Builder.create(WhiteGooCatEntity::new, SpawnGroup.MONSTER).dimensions(0.6f, 1.95f).eyeHeight(1.74f).maxTrackingRange(8));
    public static final EntityType<GooSharkEntity> GOO_SHARK = register("goo_shark",
            EntityType.Builder.create(GooSharkEntity::new, SpawnGroup.MONSTER).dimensions(0.6f, 1.95f).eyeHeight(1.74f).maxTrackingRange(8));

    private static <T extends net.minecraft.entity.Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
        return Registry.register(Registries.ENTITY_TYPE, LatexOutbreak.id(name), builder.build(name));
    }

    public static void init() {
        FabricDefaultAttributeRegistry.register(DARK_GOO_WOLF, DarkGooWolfEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(WHITE_GOO_CAT, WhiteGooCatEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(GOO_SHARK, GooSharkEntity.createAttributes());

        SpawnRestriction.register(DARK_GOO_WOLF, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, HostileEntity::canSpawnInDark);
        SpawnRestriction.register(WHITE_GOO_CAT, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, HostileEntity::canSpawnInDark);
        SpawnRestriction.register(GOO_SHARK, SpawnLocationTypes.IN_WATER, Heightmap.Type.OCEAN_FLOOR, GooSharkEntity::canSharkSpawn);

        // Dark wolves like forests and taigas, white cats like snowy and mountain biomes, sharks live in water.
        BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld().and(BiomeSelectors.tag(BiomeTags.IS_FOREST).or(BiomeSelectors.tag(BiomeTags.IS_TAIGA))),
                SpawnGroup.MONSTER, DARK_GOO_WOLF, 60, 1, 3);
        BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld().and(BiomeSelectors.tag(BiomeTags.IS_MOUNTAIN).or(BiomeSelectors.tag(BiomeTags.SPAWNS_SNOW_FOXES))),
                SpawnGroup.MONSTER, WHITE_GOO_CAT, 60, 1, 3);
        BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), SpawnGroup.MONSTER, DARK_GOO_WOLF, 12, 1, 2);
        BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), SpawnGroup.MONSTER, WHITE_GOO_CAT, 12, 1, 2);
        BiomeModifications.addSpawn(BiomeSelectors.tag(BiomeTags.IS_OCEAN).or(BiomeSelectors.tag(BiomeTags.IS_RIVER)),
                SpawnGroup.MONSTER, GOO_SHARK, 30, 1, 2);
    }

    private ModEntities() { }
}
