package com.latexoutbreak;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Tuning knobs, saved in {@code config/latexoutbreak-common.toml}. The defaults are the mod's intended balance;
 * every value can be changed without restarting the world (it is read each time it's used).
 */
public final class LatexConfig {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.DoubleValue INFECTION_MULTIPLIER;
    public static final ModConfigSpec.IntValue GROWTH_SECONDS;
    public static final ModConfigSpec.IntValue CURE_IMMUNITY_SECONDS;
    public static final ModConfigSpec.BooleanValue VILLAGER_CONVERSION;

    public static final ModConfigSpec.DoubleValue SPAWN_RATE;
    public static final ModConfigSpec.DoubleValue CREATURE_HEALTH;
    public static final ModConfigSpec.DoubleValue CREATURE_DAMAGE;

    public static final ModConfigSpec.IntValue RESEARCH_SAMPLES;
    public static final ModConfigSpec.IntValue IMMUNITY_SERUM_STRAINS;
    public static final ModConfigSpec.IntValue HAZMAT_STRAINS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();

        b.comment("How the infection spreads").push("infection");
        INFECTION_MULTIPLIER = b.comment("Multiplies the infection added by creature hits, goo spit, goo puddles and",
                        "transformed players. 0.5 = half as much per hit. Syringes are not affected.")
                .defineInRange("infectionMultiplier", 1.0, 0.0, 10.0);
        GROWTH_SECONDS = b.comment("Once infected, the infection grows by 1% every this many seconds.",
                        "5 gives about 8 minutes from the first hit to a full transformation.")
                .defineInRange("growthSeconds", 5, 1, 600);
        CURE_IMMUNITY_SECONDS = b.comment("Seconds of immunity granted by antiserum and strain cures.")
                .defineInRange("cureImmunitySeconds", 180, 0, 24000);
        VILLAGER_CONVERSION = b.comment("Whether villagers killed by creatures turn into creatures.")
                .define("villagerConversion", true);
        b.pop();

        b.comment("Creature spawning and strength").push("creatures");
        SPAWN_RATE = b.comment("Fraction of natural creature spawns that are allowed. 1.0 = all, 0.5 = half, 0 = none.",
                        "Spawn eggs, spawners, nests and conversions are not affected.")
                .defineInRange("spawnRate", 1.0, 0.0, 1.0);
        CREATURE_HEALTH = b.comment("Multiplies the max health of every creature.")
                .defineInRange("healthMultiplier", 1.0, 0.1, 10.0);
        CREATURE_DAMAGE = b.comment("Multiplies the attack damage of every creature.")
                .defineInRange("damageMultiplier", 1.0, 0.0, 10.0);
        b.pop();

        b.comment("Research table progression").push("research");
        RESEARCH_SAMPLES = b.comment("Samples of one strain needed to finish researching it.")
                .defineInRange("samplesPerStrain", 3, 1, 64);
        IMMUNITY_SERUM_STRAINS = b.comment("Strains you must research to unlock the Immunity Serum.")
                .defineInRange("immunitySerumStrains", 3, 0, 10);
        HAZMAT_STRAINS = b.comment("Strains you must research to unlock the Hazmat Suit.")
                .defineInRange("hazmatStrains", 5, 0, 10);
        b.pop();

        SPEC = b.build();
    }

    /** Infection from a hit after the multiplier, never rounding a real hit down to nothing. */
    public static int scaleInfection(int amount) {
        if (amount <= 0) return amount;
        double m = INFECTION_MULTIPLIER.get();
        if (m <= 0) return 0;
        return Math.max(1, (int) Math.round(amount * m));
    }

    private LatexConfig() { }
}
