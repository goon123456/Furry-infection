package com.latexoutbreak.infection;

import net.minecraft.util.Formatting;

/** The different latex strains. Each beast spreads its own strain. */
public enum Strain {
    NONE("none", Formatting.GRAY),
    DARK("dark", Formatting.DARK_PURPLE),
    WHITE("white", Formatting.WHITE),
    SHARK("shark", Formatting.AQUA),
    FOX("fox", Formatting.GOLD),
    TIGER("tiger", Formatting.YELLOW),
    DRAGON("dragon", Formatting.GREEN),
    BAT("bat", Formatting.DARK_RED),
    SNAKE("snake", Formatting.DARK_GREEN),
    SQUID("squid", Formatting.LIGHT_PURPLE),
    DEER("deer", Formatting.DARK_AQUA);

    private final String id;
    private final Formatting color;

    Strain(String id, Formatting color) {
        this.id = id;
        this.color = color;
    }

    public String id() { return id; }
    public Formatting color() { return color; }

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
