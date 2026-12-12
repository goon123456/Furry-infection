package com.latexoutbreak.lab;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.gossip.GossipType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Villagers know what a dart pistol means: they run from it, and iron golems defend them when darted. */
public final class VillagerReactions {
    private static final double SCARE_RANGE = 10;
    private static final double GOLEM_RANGE = 24;

    static void init() {
        NeoForge.EVENT_BUS.addListener((EntityTickEvent.Post e) -> {
            if (e.getEntity() instanceof Villager v && v.level() instanceof ServerLevel && v.tickCount % 10 == 0) scare(v);
        });
    }

    private static boolean armed(Player p) {
        return !p.isSpectator() && (p.getMainHandItem().is(LabRegistry.DART_PISTOL.get())
                || p.getOffhandItem().is(LabRegistry.DART_PISTOL.get()));
    }

    /** A villager near someone holding a dart pistol panics and flees from them. */
    private static void scare(Villager v) {
        if (Capture.isRestrained(v) || v.isSleeping()) return;
        Player threat = v.level().getNearestPlayer(v.getX(), v.getY(), v.getZ(), SCARE_RANGE,
                e -> e instanceof Player p && armed(p) && v.hasLineOfSight(p));
        if (threat == null) return;
        Brain<Villager> brain = v.getBrain();
        brain.setMemoryWithExpiry(MemoryModuleType.HURT_BY, v.damageSources().playerAttack(threat), 60);
        brain.setMemoryWithExpiry(MemoryModuleType.HURT_BY_ENTITY, threat, 60);
    }

    /** Someone darted a villager: it remembers, and every iron golem nearby goes after the shooter. */
    static void darted(AbstractVillager villager, Player shooter) {
        if (shooter.isCreative() || shooter.isSpectator()) return;
        if (villager instanceof Villager v) {
            v.getGossips().add(shooter.getUUID(), GossipType.MINOR_NEGATIVE, 25);
        }
        for (IronGolem golem : villager.level().getEntitiesOfClass(IronGolem.class, villager.getBoundingBox().inflate(GOLEM_RANGE))) {
            if (golem.isPlayerCreated() || Capture.isRestrained(golem)) continue;
            golem.setTarget(shooter);
            golem.setPersistentAngerTarget(shooter.getUUID());
            golem.startPersistentAngerTimer();
        }
    }

    private VillagerReactions() { }
}
