package com.latexoutbreak.entity;

import com.latexoutbreak.LatexOutbreak;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Entity types, attributes and spawn rules. Which biomes each creature spawns in is data-driven:
 * see data/latexoutbreak/neoforge/biome_modifier/.
 */
public final class ModEntities {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, LatexOutbreak.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<DarkGooWolfEntity>> DARK_GOO_WOLF = beast("dark_goo_wolf", DarkGooWolfEntity::new, 0.6f, 1.95f);
    public static final DeferredHolder<EntityType<?>, EntityType<WhiteGooCatEntity>> WHITE_GOO_CAT = beast("white_goo_cat", WhiteGooCatEntity::new, 0.6f, 1.95f);
    public static final DeferredHolder<EntityType<?>, EntityType<GooSharkEntity>> GOO_SHARK = beast("goo_shark", GooSharkEntity::new, 0.6f, 1.95f);
    public static final DeferredHolder<EntityType<?>, EntityType<GooFoxEntity>> GOO_FOX = beast("goo_fox", GooFoxEntity::new, 0.6f, 1.95f);
    public static final DeferredHolder<EntityType<?>, EntityType<GooTigerEntity>> GOO_TIGER = beast("goo_tiger", GooTigerEntity::new, 0.7f, 2.2f);
    public static final DeferredHolder<EntityType<?>, EntityType<GooDragonEntity>> GOO_DRAGON = beast("goo_dragon", GooDragonEntity::new, 0.6f, 1.95f);
    public static final DeferredHolder<EntityType<?>, EntityType<GooBatEntity>> GOO_BAT = beast("goo_bat", GooBatEntity::new, 0.45f, 1.0f);
    public static final DeferredHolder<EntityType<?>, EntityType<GooSnakeEntity>> GOO_SNAKE = beast("goo_snake", GooSnakeEntity::new, 0.6f, 1.95f);
    public static final DeferredHolder<EntityType<?>, EntityType<GooSquidEntity>> GOO_SQUID = beast("goo_squid", GooSquidEntity::new, 0.6f, 1.95f);
    public static final DeferredHolder<EntityType<?>, EntityType<GooDeerEntity>> GOO_DEER = beast("goo_deer", GooDeerEntity::new, 0.6f, 1.95f);

    public static final DeferredHolder<EntityType<?>, EntityType<LumenOtterEntity>> LUMEN_OTTER = register("lumen_otter",
            () -> EntityType.Builder.of(LumenOtterEntity::new, MobCategory.CREATURE).sized(0.5f, 1.1f).eyeHeight(0.95f).clientTrackingRange(10));

    public static final DeferredHolder<EntityType<?>, EntityType<GooSpitEntity>> GOO_SPIT = register("goo_spit",
            () -> EntityType.Builder.<GooSpitEntity>of(GooSpitEntity::new, MobCategory.MISC).sized(0.25f, 0.25f)
                    .clientTrackingRange(4).updateInterval(10));

    private static <T extends Mob> DeferredHolder<EntityType<?>, EntityType<T>> beast(String name, EntityType.EntityFactory<T> factory, float width, float height) {
        return register(name, () -> EntityType.Builder.of(factory, MobCategory.MONSTER).sized(width, height)
                .eyeHeight(height * 0.89f).clientTrackingRange(8));
    }

    private static <T extends Entity> DeferredHolder<EntityType<?>, EntityType<T>> register(String name, java.util.function.Supplier<EntityType.Builder<T>> builder) {
        return ENTITIES.register(name, () -> builder.get().build(name));
    }

    public static void init(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener(ModEntities::attributes);
        modBus.addListener(ModEntities::spawnPlacements);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(DARK_GOO_WOLF.get(), DarkGooWolfEntity.createAttributes().build());
        event.put(WHITE_GOO_CAT.get(), WhiteGooCatEntity.createAttributes().build());
        event.put(GOO_SHARK.get(), GooSharkEntity.createAttributes().build());
        event.put(GOO_FOX.get(), GooFoxEntity.createAttributes().build());
        event.put(GOO_TIGER.get(), GooTigerEntity.createAttributes().build());
        event.put(GOO_DRAGON.get(), GooDragonEntity.createAttributes().build());
        event.put(GOO_BAT.get(), GooBatEntity.createAttributes().build());
        event.put(GOO_SNAKE.get(), GooSnakeEntity.createAttributes().build());
        event.put(GOO_SQUID.get(), GooSquidEntity.createAttributes().build());
        event.put(GOO_DEER.get(), GooDeerEntity.createAttributes().build());
        event.put(LUMEN_OTTER.get(), LumenOtterEntity.createAttributes().build());
    }

    private static void spawnPlacements(RegisterSpawnPlacementsEvent event) {
        var replace = RegisterSpawnPlacementsEvent.Operation.REPLACE;
        Heightmap.Types ground = Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;
        event.register(DARK_GOO_WOLF.get(), SpawnPlacementTypes.ON_GROUND, ground, Monster::checkMonsterSpawnRules, replace);
        event.register(WHITE_GOO_CAT.get(), SpawnPlacementTypes.ON_GROUND, ground, Monster::checkMonsterSpawnRules, replace);
        event.register(GOO_FOX.get(), SpawnPlacementTypes.ON_GROUND, ground, Monster::checkMonsterSpawnRules, replace);
        event.register(GOO_TIGER.get(), SpawnPlacementTypes.ON_GROUND, ground, Monster::checkMonsterSpawnRules, replace);
        event.register(GOO_DRAGON.get(), SpawnPlacementTypes.ON_GROUND, ground, Monster::checkMonsterSpawnRules, replace);
        event.register(GOO_SNAKE.get(), SpawnPlacementTypes.ON_GROUND, ground, Monster::checkMonsterSpawnRules, replace);
        event.register(GOO_DEER.get(), SpawnPlacementTypes.ON_GROUND, ground, Monster::checkMonsterSpawnRules, replace);
        event.register(LUMEN_OTTER.get(), SpawnPlacementTypes.ON_GROUND, ground, LumenOtterEntity::canOtterSpawn, replace);
        event.register(GOO_BAT.get(), SpawnPlacementTypes.ON_GROUND, ground, GooBatEntity::canBatSpawn, replace);
        event.register(GOO_SHARK.get(), SpawnPlacementTypes.IN_WATER, Heightmap.Types.OCEAN_FLOOR, GooSharkEntity::canSharkSpawn, replace);
        event.register(GOO_SQUID.get(), SpawnPlacementTypes.IN_WATER, Heightmap.Types.OCEAN_FLOOR, GooSquidEntity::canSquidSpawn, replace);
    }

    private ModEntities() { }
}
