package com.latexoutbreak.infection;

import net.minecraft.ChatFormatting;

/** The different latex strains. Each beast spreads its own strain. */
public enum Strain {
    NONE("none", ChatFormatting.GRAY, 0x808080),
    DARK("dark", ChatFormatting.DARK_PURPLE, 0x2a2238),
    WHITE("white", ChatFormatting.WHITE, 0xf0f0f6),
    SHARK("shark", ChatFormatting.AQUA, 0x5a86b0),
    FOX("fox", ChatFormatting.GOLD, 0xe2762c),
    TIGER("tiger", ChatFormatting.YELLOW, 0xf0a040),
    DRAGON("dragon", ChatFormatting.GREEN, 0x3a9a68),
    BAT("bat", ChatFormatting.DARK_RED, 0x7a5470),
    SNAKE("snake", ChatFormatting.DARK_GREEN, 0x6cb848),
    SQUID("squid", ChatFormatting.LIGHT_PURPLE, 0xd860a0),
    DEER("deer", ChatFormatting.DARK_AQUA, 0xb88050);

    private final String id;
    private final ChatFormatting color;
    private final int liquidColor;

    Strain(String id, ChatFormatting color, int liquidColor) {
        this.id = id;
        this.color = color;
        this.liquidColor = liquidColor;
    }

    public String id() { return id; }
    public ChatFormatting color() { return color; }
    /** RGB color of this strain's serum in vials and syringes. */
    public int liquidColor() { return liquidColor; }

    public static Strain byId(String id) {
        for (Strain s : values()) if (s.id.equals(id)) return s;
        return NONE;
    }

    /** Strains that live in water (they don't take part in land rivalries). */
    public boolean aquatic() { return this == SHARK || this == SQUID; }

    public static Strain byOrdinal(int i) {
        Strain[] v = values();
        return i >= 0 && i < v.length ? v[i] : NONE;
    }
}
