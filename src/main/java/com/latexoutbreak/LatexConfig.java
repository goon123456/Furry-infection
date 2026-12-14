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
    public static final ModConfigSpec.BooleanValue USE_COVER;

    public static final ModConfigSpec.BooleanValue GUN_BALANCE;
    public static final ModConfigSpec.DoubleValue GUN_HEALTH;
    public static final ModConfigSpec.DoubleValue GUN_HEADSHOT;
    public static final ModConfigSpec.DoubleValue GUN_BODY_REDUCTION;
    public static final ModConfigSpec.BooleanValue GUN_FLINCH;
    public static final ModConfigSpec.IntValue GUN_ALERT_RADIUS;

    public static final ModConfigSpec.BooleanValue VOICE_ENABLED;
    public static final ModConfigSpec.IntValue VOICE_RADIUS;
    public static final ModConfigSpec.IntValue VOICE_WHISPER_RADIUS;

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
        USE_COVER = b.comment("Whether creatures being shot at (guns, bows, crossbows) take cover, wait for a pause in the",
                        "shooting and weave as they close in. Off, they run straight at the shooter.")
                .define("takeCover", true);
        b.pop();

        b.comment("Balance for gun mods. Only used when TACZ (Timeless and Classics Zero) is installed.").push("guns");
        GUN_BALANCE = b.comment("Raise creature health and apply the rules below when TACZ is installed.",
                        "With it off (or without TACZ), creatures keep their melee balance.")
                .define("enabled", true);
        GUN_HEALTH = b.comment("Multiplies the gun-balance health (a dark goo wolf takes about 8 rifle body shots at 1.0).")
                .defineInRange("healthMultiplier", 1.0, 0.1, 10.0);
        GUN_HEADSHOT = b.comment("Extra damage multiplier for bullets that hit a creature's head (on top of TACZ's own headshot bonus).")
                .defineInRange("headshotMultiplier", 1.5, 1.0, 10.0);
        GUN_BODY_REDUCTION = b.comment("Fraction of bullet damage the goo soaks up on body shots. Headshots, fire and explosions are not reduced.")
                .defineInRange("bodyShotReduction", 0.15, 0.0, 0.9);
        GUN_FLINCH = b.comment("Whether bullets briefly stagger creatures (heavy ones like the tiger and alpha wolves shrug it off).")
                .define("flinch", true);
        GUN_ALERT_RADIUS = b.comment("Creatures within this many blocks of a gunshot come after the shooter. 0 turns it off.")
                .defineInRange("gunshotAlertRadius", 32, 0, 128);
        b.pop();

        b.comment("Simple Voice Chat. Only used when Simple Voice Chat is installed.").push("voice");
        VOICE_ENABLED = b.comment("Whether creatures can hear players talking in voice chat.")
                .define("creaturesHearVoices", true);
        VOICE_RADIUS = b.comment("How far (blocks) creatures hear normal talking. Shouting carries up to twice as far, quiet talk less.")
                .defineInRange("talkRadius", 16, 0, 64);
        VOICE_WHISPER_RADIUS = b.comment("How far (blocks) creatures hear whispering.")
                .defineInRange("whisperRadius", 4, 0, 64);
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
