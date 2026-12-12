package com.latexoutbreak.client.anim;

import com.latexoutbreak.anim.BeastAction;
import com.latexoutbreak.network.BeastActionPayload;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

/**
 * Which one-off animation each entity is playing, keyed by entity id. Entries are keyed by id rather than entity so
 * an action sent along with a brand-new entity (a hatchling) still plays once the entity shows up.
 */
public final class ClientBeastActions {
    public record Active(BeastAction action, long start) { }

    private static final Map<Integer, Active> ACTIVE = new HashMap<>();

    public static void accept(BeastActionPayload p) {
        BeastAction action = BeastAction.byId(p.action());
        Minecraft mc = Minecraft.getInstance();
        if (action == null || mc.level == null) return;
        ACTIVE.put(p.entityId(), new Active(action, mc.level.getGameTime()));
    }

    /** The action an entity is playing right now, or null. */
    public static Active get(Entity entity) {
        Active a = ACTIVE.get(entity.getId());
        if (a == null) return null;
        if (entity.level().getGameTime() - a.start() > a.action().duration()) {
            ACTIVE.remove(entity.getId());
            return null;
        }
        return a;
    }

    /** 0..1 through the given action if the entity is playing it, else -1. */
    public static float progress(Entity entity, BeastAction action, float partialTick) {
        Active a = get(entity);
        if (a == null || a.action() != action) return -1;
        float t = (entity.level().getGameTime() - a.start() + partialTick) / a.action().duration();
        return Math.max(0, Math.min(1, t));
    }

    /** Stops whatever the entity is playing (a sitting player who walks off). */
    public static void stop(Entity entity) { ACTIVE.remove(entity.getId()); }

    public static void clear() { ACTIVE.clear(); }

    private ClientBeastActions() { }
}
