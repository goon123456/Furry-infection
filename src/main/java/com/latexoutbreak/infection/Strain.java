package com.latexoutbreak.infection;

import net.minecraft.ChatFormatting;

/** The different latex strains. Each beast spreads its own strain. */
public enum Strain {
    NONE("none", ChatFormatting.GRAY),
    DARK("dark", ChatFormatting.DARK_PURPLE),
    WHITE("white", ChatFormatting.WHITE),
    SHARK("shark", ChatFormatting.AQUA),
    FOX("fox", ChatFormatting.GOLD),
    TIGER("tiger", ChatFormatting.YELLOW),
    DRAGON("dragon", ChatFormatting.GREEN),
    BAT("bat", ChatFormatting.DARK_RED),
    SNAKE("snake", ChatFormatting.DARK_GREEN),
    SQUID("squid", ChatFormatting.LIGHT_PURPLE),
    DEER("deer", ChatFormatting.DARK_AQUA);

    private final String id;
    private final ChatFormatting color;

    Strain(String id, ChatFormatting color) {
        this.id = id;
        this.color = color;
    }

    public String id() { return id; }
    public ChatFormatting color() { return color; }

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
