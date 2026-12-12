package com.latexoutbreak.client;

import com.latexoutbreak.infection.Strain;
import com.latexoutbreak.network.InfectionSyncPayload;

import java.util.HashMap;
import java.util.Map;

/** What this client knows about every player's infection, keyed by entity id. */
public final class ClientInfectionState {
    /** hybrid is NONE unless the player is a fusion of two strains. */
    public record Entry(Strain strain, boolean transformed, int progress, Strain hybrid) {
        public boolean isHybrid() { return hybrid != Strain.NONE && hybrid != strain; }
    }

    private static final Map<Integer, Entry> ENTRIES = new HashMap<>();

    public static void accept(InfectionSyncPayload p) {
        if (!p.transformed() && p.progress() <= 0) ENTRIES.remove(p.entityId());
        else ENTRIES.put(p.entityId(), new Entry(Strain.byOrdinal(p.strain()), p.transformed(), p.progress(), Strain.byOrdinal(p.hybrid())));
    }

    public static Entry get(int entityId) { return ENTRIES.get(entityId); }

    public static void clear() { ENTRIES.clear(); }

    private ClientInfectionState() { }
}
