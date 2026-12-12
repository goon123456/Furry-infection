package com.latexoutbreak.lab;

import com.latexoutbreak.infection.Strain;
import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** What a syringe holds: nothing, a strain's serum, or antiserum. Stored as "empty", "antiserum", "purified" or "strain:<id>". */
public record SyringeContents(Kind kind, Strain strain) {
    public enum Kind { EMPTY, STRAIN, ANTISERUM, PURIFIED }

    public static final SyringeContents EMPTY = new SyringeContents(Kind.EMPTY, Strain.NONE);
    public static final SyringeContents ANTISERUM = new SyringeContents(Kind.ANTISERUM, Strain.NONE);
    public static final SyringeContents PURIFIED = new SyringeContents(Kind.PURIFIED, Strain.NONE);

    public static SyringeContents of(Strain strain) {
        return new SyringeContents(Kind.STRAIN, strain);
    }

    public boolean isEmpty() { return kind == Kind.EMPTY; }

    /** ARGB color of the liquid. */
    public int color() {
        return 0xE0000000 | switch (kind) {
            case STRAIN -> strain.liquidColor();
            case ANTISERUM -> 0x8fd47a;
            case PURIFIED -> 0xd6ecff;
            case EMPTY -> 0xffffff;
        };
    }

    public String serialize() {
        return switch (kind) {
            case EMPTY -> "empty";
            case ANTISERUM -> "antiserum";
            case PURIFIED -> "purified";
            case STRAIN -> "strain:" + strain.id();
        };
    }

    public static SyringeContents parse(String s) {
        if (s.startsWith("strain:")) {
            Strain strain = Strain.byId(s.substring(7));
            return strain == Strain.NONE ? EMPTY : of(strain);
        }
        return switch (s) {
            case "antiserum" -> ANTISERUM;
            case "purified" -> PURIFIED;
            default -> EMPTY;
        };
    }

    public static final Codec<SyringeContents> CODEC = Codec.STRING.xmap(SyringeContents::parse, SyringeContents::serialize);
    public static final StreamCodec<ByteBuf, SyringeContents> STREAM_CODEC =
            ByteBufCodecs.STRING_UTF8.map(SyringeContents::parse, SyringeContents::serialize);
}
