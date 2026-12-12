package com.latexoutbreak.facility;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Transformed players sneak into a vent to squeeze in: they drop to a crawl and stay that way while they're in or next
 * to vents, or until there's room to stand. Runs on both sides so the client predicts the same pose.
 */
public final class VentCrawl {
    private static final Set<UUID> CLIENT = new HashSet<>();
    private static final Set<UUID> SERVER = new HashSet<>();

    public static void init() {
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Pre e) -> tick(e.getEntity()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> SERVER.remove(e.getEntity().getUUID()));
    }

    private static void tick(Player player) {
        Set<UUID> ours = player.level().isClientSide ? CLIENT : SERVER;
        UUID id = player.getUUID();
        boolean able = VentBlock.canSqueeze(player) && !player.isSpectator() && !player.getAbilities().flying && !player.isPassenger();
        if (!ours.contains(id)) {
            if (able && player.isShiftKeyDown() && player.getForcedPose() == null && touchesVent(player)) {
                player.setForcedPose(Pose.SWIMMING);
                ours.add(id);
            }
        } else if (!able || !(touchesVent(player) || !fitsStanding(player))) {
            if (player.getForcedPose() == Pose.SWIMMING) player.setForcedPose(null);
            ours.remove(id);
        }
    }

    /** A vent at foot level, in or right next to the player. */
    private static boolean touchesVent(Player player) {
        AABB box = player.getBoundingBox().inflate(0.35, 0, 0.35);
        BlockPos min = BlockPos.containing(box.minX, box.minY + 0.05, box.minZ);
        BlockPos max = BlockPos.containing(box.maxX, box.minY + 0.9, box.maxZ);
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            if (player.level().getBlockState(pos).getBlock() instanceof VentBlock) return true;
        }
        return false;
    }

    private static boolean fitsStanding(Player player) {
        AABB standing = player.getDimensions(Pose.STANDING).makeBoundingBox(player.position()).deflate(1.0E-7);
        return player.level().noCollision(player, standing);
    }

    private VentCrawl() { }
}
