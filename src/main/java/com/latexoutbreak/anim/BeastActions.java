package com.latexoutbreak.anim;

import com.latexoutbreak.infection.Infection;
import com.latexoutbreak.network.BeastActionPayload;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;

/** Server side: starts animations on entities for everyone who can see them. */
public final class BeastActions {
    private static final int EMOTE_COOLDOWN = 10;
    private static final Map<UUID, Long> LAST_EMOTE = new HashMap<>();

    public static void play(Entity entity, BeastAction action) {
        if (entity.level().isClientSide) return;
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity, new BeastActionPayload(entity.getId(), action.ordinal()));
    }

    /** A transformed player asked for an emote. */
    public static void emote(ServerPlayer player, int actionId) {
        BeastAction action = BeastAction.byId(actionId);
        if (action == null || !action.emote() || Infection.beastStrain(player) == null || player.isSpectator()) return;
        long now = player.serverLevel().getGameTime();
        Long last = LAST_EMOTE.get(player.getUUID());
        if (last != null && now - last < EMOTE_COOLDOWN && now >= last) return;
        LAST_EMOTE.put(player.getUUID(), now);
        if (action == BeastAction.EMOTE_HOWL) {
            Infection.call(player); // sound + its own HOWL animation
            return;
        }
        play(player, action);
    }

    public static void forget(UUID player) { LAST_EMOTE.remove(player); }

    private BeastActions() { }
}
