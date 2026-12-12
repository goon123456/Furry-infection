package com.latexoutbreak.infection;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Per-player infection state, stored as a persistent data attachment.
 *
 * @param progress    0..100, how far the infection has spread
 * @param strain      the strain the player is infected with / transformed into (the dominant one in a hybrid)
 * @param transformed true once the player has fully turned into a latex beast
 * @param immunity    ticks of immunity left (granted by antiserum)
 * @param hybrid      a second strain mixed in by a hit from a different strain while infected, or NONE
 */
public record InfectionData(int progress, Strain strain, boolean transformed, int immunity, Strain hybrid) {
    public static final InfectionData CLEAN = new InfectionData(0, Strain.NONE, false, 0, Strain.NONE);

    private static final Codec<Strain> STRAIN = Codec.STRING.xmap(Strain::byId, Strain::id);

    public static final Codec<InfectionData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("progress").forGetter(InfectionData::progress),
            STRAIN.fieldOf("strain").forGetter(InfectionData::strain),
            Codec.BOOL.fieldOf("transformed").forGetter(InfectionData::transformed),
            Codec.INT.fieldOf("immunity").forGetter(InfectionData::immunity),
            // Optional so saves from before fusion still load.
            STRAIN.optionalFieldOf("hybrid", Strain.NONE).forGetter(InfectionData::hybrid)
    ).apply(i, InfectionData::new));

    public InfectionData(int progress, Strain strain, boolean transformed, int immunity) {
        this(progress, strain, transformed, immunity, Strain.NONE);
    }

    public boolean infected() { return progress > 0 && !transformed; }
    public boolean isHybrid() { return hybrid != Strain.NONE && hybrid != strain; }
    /** True if this player's strain, or the strain mixed into it, is the given one. */
    public boolean has(Strain s) { return strain == s || (isHybrid() && hybrid == s); }

    public InfectionData withProgress(int p) { return new InfectionData(Math.max(0, Math.min(100, p)), strain, transformed, immunity, hybrid); }
    public InfectionData withStrain(Strain s) { return new InfectionData(progress, s, transformed, immunity, hybrid); }
    public InfectionData withTransformed(boolean t) { return new InfectionData(progress, strain, t, immunity, hybrid); }
    public InfectionData withImmunity(int ticks) { return new InfectionData(progress, strain, transformed, Math.max(0, ticks), hybrid); }
    public InfectionData withHybrid(Strain s) { return new InfectionData(progress, strain, transformed, immunity, s); }
}
