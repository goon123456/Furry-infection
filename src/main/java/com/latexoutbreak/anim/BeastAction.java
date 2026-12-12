package com.latexoutbreak.anim;

/**
 * One-off animations the server tells clients to play on a creature or a transformed player. The pose itself is
 * worked out on the client (see client.anim.BeastAnimator); this only says what to play and for how long.
 */
public enum BeastAction {
    /** Head thrown back in a howl/roar: alpha wolves picking prey, players pressing the call key. */
    HOWL(40, false),
    /** A leap at prey with claws out: stalkers and pouncing tigers. */
    LUNGE(14, false),
    /** An ambusher melting down into a puddle... */
    MELT(16, false),
    /** ...and bursting back up out of it. */
    SPRING(12, false),
    /** Drawing a defeated rival's goo into itself. */
    ABSORB(30, false),
    /** A juvenile uncurling as it hatches from a crystal. */
    HATCH(30, false),
    /** A juvenile shuddering and stretching as it grows up. */
    GROW(24, false),
    /** A dragon rearing back before it spits. */
    SPIT(14, false),
    /** A player's body turning to goo, from the feet up. */
    TRANSFORM(60, false),

    // Emotes for transformed players (the emote key).
    SIT(20 * 60 * 5, true),
    STRETCH(40, true),
    WAG(50, true),
    SNIFF(40, true),
    SHAKE(30, true),
    EMOTE_HOWL(40, true);

    private final int duration;
    private final boolean emote;

    BeastAction(int duration, boolean emote) {
        this.duration = duration;
        this.emote = emote;
    }

    public int duration() { return duration; }
    public boolean emote() { return emote; }

    public static BeastAction byId(int id) {
        BeastAction[] v = values();
        return id >= 0 && id < v.length ? v[id] : null;
    }
}
