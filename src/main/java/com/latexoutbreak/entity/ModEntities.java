package com.latexoutbreak.entity;

import com.latexoutbreak.LatexOutbreak;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectionContext;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.SpawnLocationTypes;
import net.minecraft.entity.SpawnRestriction;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.world.Heightmap;
import net.minecraft.world.biome.BiomeKeys;

import java.util.function.Predicate;

public final class ModEntities {
    public static final EntityType<DarkGooWolfEntity> DARK_GOO_WOLF = beast("dark_goo_wolf", DarkGooWolfEntity::new, 0.6f, 1.95f);
    public static final EntityType<WhiteGooCatEntity> WHITE_GOO_CAT = beast("white_goo_cat", WhiteGooCatEntity::new, 0.6f, 1.95f);
    public static final EntityType<GooSharkEntity> GOO_SHARK = beast("goo_shark", GooSharkEntity::new, 0.6f, 1.95f);
    public static final EntityType<GooFoxEntity> GOO_FOX = beast("goo_fox", GooFoxEntity::new, 0.6f, 1.95f);
    public static final EntityType<GooTigerEntity> GOO_TIGER = beast("goo_tiger", GooTigerEntity::new, 0.7f, 2.2f);
    public static final EntityType<GooDragonEntity> GOO_DRAGON = beast("goo_dragon", GooDragonEntity::new, 0.6f, 1.95f);
    public static final EntityType<GooBatEntity> GOO_BAT = beast("goo_bat", GooBatEntity::new, 0.45f, 1.0f);
    public static final EntityType<GooSnakeEntity> GOO_SNAKE = beast("goo_snake", GooSnakeEntity::new, 0.6f, 1.95f);
    public static final EntityType<GooSquidEntity> GOO_SQUID = beast("goo_squid", GooSquidEntity::new, 0.6f, 1.95f);
    public static final EntityType<GooDeerEntity> GOO_DEER = beast("goo_deer", GooDeerEntity::new, 0.6f, 1.95f);

    public static final EntityType<GooSpitEntity> GOO_SPIT = register("goo_spit",
            EntityType.Builder.<GooSpitEntity>create(GooSpitEntity::new, SpawnGroup.MISC).dimensions(0.25f, 0.25f)
                    .maxTrackingRange(4).trackingTickInterval(10));

    private static <T extends MobEntity> EntityType<T> beast(String name, EntityType.EntityFactory<T> factory, float width, float height) {
        return register(name, EntityType.Builder.create(factory, SpawnGroup.MONSTER).dimensions(width, height)
                .eyeHeight(height * 0.89f).maxTrackingRange(8));
    }

    private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
        return Registry.register(Registries.ENTITY_TYPE, LatexOutbreak.id(name), builder.build(name));
    }

    private static Predicate<BiomeSelectionContext> tags(net.minecraft.registry.tag.TagKey<net.minecraft.world.biome.Biome>... tags) {
        Predicate<BiomeSelectionContext> p = c -> false;
        for (var t : tags) p = p.or(BiomeSelectors.tag(t));
        return p;
    }

    private static void spawn(Predicate<BiomeSelectionContext> where, EntityType<?> type, int weight, int min, int max) {
        BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld().and(where), SpawnGroup.MONSTER, type, weight, min, max);
    }

    @SuppressWarnings("unchecked")
    public static void init() {
        FabricDefaultAttributeRegistry.register(DARK_GOO_WOLF, DarkGooWolfEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(WHITE_GOO_CAT, WhiteGooCatEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(GOO_SHARK, GooSharkEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(GOO_FOX, GooFoxEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(GOO_TIGER, GooTigerEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(GOO_DRAGON, GooDragonEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(GOO_BAT, GooBatEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(GOO_SNAKE, GooSnakeEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(GOO_SQUID, GooSquidEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(GOO_DEER, GooDeerEntity.createAttributes());

        Heightmap.Type ground = Heightmap.Type.MOTION_BLOCKING_NO_LEAVES;
        SpawnRestriction.register(DARK_GOO_WOLF, SpawnLocationTypes.ON_GROUND, ground, HostileEntity::canSpawnInDark);
        SpawnRestriction.register(WHITE_GOO_CAT, SpawnLocationTypes.ON_GROUND, ground, HostileEntity::canSpawnInDark);
        SpawnRestriction.register(GOO_FOX, SpawnLocationTypes.ON_GROUND, ground, HostileEntity::canSpawnInDark);
        SpawnRestriction.register(GOO_TIGER, SpawnLocationTypes.ON_GROUND, ground, HostileEntity::canSpawnInDark);
        SpawnRestriction.register(GOO_DRAGON, SpawnLocationTypes.ON_GROUND, ground, HostileEntity::canSpawnInDark);
        SpawnRestriction.register(GOO_SNAKE, SpawnLocationTypes.ON_GROUND, ground, HostileEntity::canSpawnInDark);
        SpawnRestriction.register(GOO_DEER, SpawnLocationTypes.ON_GROUND, ground, HostileEntity::canSpawnInDark);
        SpawnRestriction.register(GOO_BAT, SpawnLocationTypes.ON_GROUND, ground, GooBatEntity::canBatSpawn);
        SpawnRestriction.register(GOO_SHARK, SpawnLocationTypes.IN_WATER, Heightmap.Type.OCEAN_FLOOR, GooSharkEntity::canSharkSpawn);
        SpawnRestriction.register(GOO_SQUID, SpawnLocationTypes.IN_WATER, Heightmap.Type.OCEAN_FLOOR, GooSquidEntity::canSquidSpawn);

        Predicate<BiomeSelectionContext> anywhere = c -> true;
        Predicate<BiomeSelectionContext> swamps = BiomeSelectors.includeByKey(BiomeKeys.SWAMP, BiomeKeys.MANGROVE_SWAMP);
        Predicate<BiomeSelectionContext> fields = BiomeSelectors.includeByKey(BiomeKeys.PLAINS, BiomeKeys.SUNFLOWER_PLAINS, BiomeKeys.MEADOW);

        spawn(tags(BiomeTags.IS_FOREST, BiomeTags.IS_TAIGA), DARK_GOO_WOLF, 50, 1, 3);
        spawn(tags(BiomeTags.IS_MOUNTAIN, BiomeTags.SPAWNS_SNOW_FOXES), WHITE_GOO_CAT, 50, 1, 3);
        spawn(anywhere, DARK_GOO_WOLF, 8, 1, 2);
        spawn(anywhere, WHITE_GOO_CAT, 8, 1, 2);
        spawn(tags(BiomeTags.IS_TAIGA), GOO_FOX, 40, 1, 2);
        spawn(tags(BiomeTags.IS_FOREST), GOO_FOX, 15, 1, 2);
        spawn(tags(BiomeTags.IS_JUNGLE, BiomeTags.IS_SAVANNA), GOO_TIGER, 35, 1, 1);
        spawn(tags(BiomeTags.IS_BADLANDS), GOO_DRAGON, 40, 1, 2);
        spawn(tags(BiomeTags.IS_MOUNTAIN), GOO_DRAGON, 12, 1, 1);
        spawn(anywhere, GOO_BAT, 25, 1, 3);
        spawn(tags(BiomeTags.IS_JUNGLE).or(swamps), GOO_SNAKE, 40, 1, 2);
        spawn(BiomeSelectors.includeByKey(BiomeKeys.DESERT), GOO_SNAKE, 30, 1, 2);
        spawn(fields, GOO_DEER, 35, 1, 3);
        spawn(tags(BiomeTags.IS_FOREST), GOO_DEER, 10, 1, 2);
        spawn(tags(BiomeTags.IS_OCEAN, BiomeTags.IS_RIVER), GOO_SHARK, 25, 1, 2);
        spawn(tags(BiomeTags.IS_DEEP_OCEAN), GOO_SQUID, 30, 1, 2);
        spawn(tags(BiomeTags.IS_OCEAN), GOO_SQUID, 10, 1, 1);
    }

    private ModEntities() { }
}
