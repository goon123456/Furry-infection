package com.latexoutbreak;

import com.latexoutbreak.infection.Strain;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;

import java.util.EnumMap;
import java.util.Map;

/** Every Latex Outbreak sound. The files are built by tools/gen_sounds.py and listed in sounds.json. */
public final class ModSounds {
    public record Voice(SoundEvent ambient, SoundEvent hurt, SoundEvent death, SoundEvent call) { }

    private static final Map<Strain, Voice> VOICES = new EnumMap<>(Strain.class);

    public static final SoundEvent GOO_STEP = register("goo.step");
    public static final SoundEvent HEARTBEAT = register("infection.heartbeat");
    public static final SoundEvent CREEP = register("infection.creep");
    public static final SoundEvent TRANSFORM = register("infection.transform");
    public static final SoundEvent CURE = register("infection.cure");
    public static final SoundEvent SPIT = register("dragon.spit");

    static {
        for (Strain s : Strain.values()) {
            if (s == Strain.NONE) continue;
            String id = s.id();
            VOICES.put(s, new Voice(register(id + ".ambient"), register(id + ".hurt"), register(id + ".death"), register(id + ".call")));
        }
    }

    public static Voice voice(Strain strain) {
        return VOICES.getOrDefault(strain, VOICES.get(Strain.DARK));
    }

    private static SoundEvent register(String name) {
        var id = LatexOutbreak.id(name);
        return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
    }

    public static void init() { }

    private ModSounds() { }
}
