package com.latexoutbreak.infection;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Per-player infection state, stored as a persistent data attachment.
 *
 * @param progress    0..100, how far the infection has spread
 * @param strain      the strain the player is infected with / transformed into
 * @param transformed true once the player has fully turned into a latex beast
 * @param immunity    ticks of immunity left (granted by antiserum)
 */
public record InfectionData(int progress, Strain strain, boolean transformed, int immunity) {
    public static final InfectionData CLEAN = new InfectionData(0, Strain.NONE, false, 0);

    public static final Codec<InfectionData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("progress").forGetter(InfectionData::progress),
            Codec.STRING.xmap(Strain::byId, Strain::id).fieldOf("strain").forGetter(InfectionData::strain),
            Codec.BOOL.fieldOf("transformed").forGetter(InfectionData::transformed),
            Codec.INT.fieldOf("immunity").forGetter(InfectionData::immunity)
    ).apply(i, InfectionData::new));

    public boolean infected() { return progress > 0 && !transformed; }

    public InfectionData withProgress(int p) { return new InfectionData(Math.max(0, Math.min(100, p)), strain, transformed, immunity); }
    public InfectionData withStrain(Strain s) { return new InfectionData(progress, s, transformed, immunity); }
    public InfectionData withTransformed(boolean t) { return new InfectionData(progress, strain, t, immunity); }
    public InfectionData withImmunity(int ticks) { return new InfectionData(progress, strain, transformed, Math.max(0, ticks)); }
}
