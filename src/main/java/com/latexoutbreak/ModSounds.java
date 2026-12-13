package com.latexoutbreak;

import com.latexoutbreak.infection.Strain;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;

/** Every Latex Outbreak sound. The files are built by tools/gen_sounds.py and listed in sounds.json. */
public final class ModSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, LatexOutbreak.MOD_ID);

    public record Voice(Supplier<SoundEvent> ambientSound, Supplier<SoundEvent> hurtSound,
                        Supplier<SoundEvent> deathSound, Supplier<SoundEvent> callSound) {
        public SoundEvent ambient() { return ambientSound.get(); }
        public SoundEvent hurt() { return hurtSound.get(); }
        public SoundEvent death() { return deathSound.get(); }
        public SoundEvent call() { return callSound.get(); }
    }

    private static final Map<Strain, Voice> VOICES = new EnumMap<>(Strain.class);

    public static final DeferredHolder<SoundEvent, SoundEvent> GOO_STEP = register("goo.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> HEARTBEAT = register("infection.heartbeat");
    public static final DeferredHolder<SoundEvent, SoundEvent> CREEP = register("infection.creep");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRANSFORM = register("infection.transform");
    public static final DeferredHolder<SoundEvent, SoundEvent> CURE = register("infection.cure");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPIT = register("dragon.spit");
    public static final DeferredHolder<SoundEvent, SoundEvent> DOOR_SLIDE = register("door.slide");
    public static final DeferredHolder<SoundEvent, SoundEvent> DOOR_WHEEL = register("door.wheel");
    public static final DeferredHolder<SoundEvent, SoundEvent> DOOR_BOLTS = register("door.bolts");
    public static final DeferredHolder<SoundEvent, SoundEvent> DOOR_HISS = register("door.hiss");
    public static final DeferredHolder<SoundEvent, SoundEvent> DOOR_THUD = register("door.thud");
    public static final DeferredHolder<SoundEvent, SoundEvent> DOOR_ALARM = register("door.alarm");
    public static final DeferredHolder<SoundEvent, SoundEvent> DOOR_GRIND = register("door.grind");
    public static final DeferredHolder<SoundEvent, SoundEvent> DOOR_RATTLE = register("door.rattle");
    public static final DeferredHolder<SoundEvent, SoundEvent> DOOR_IRIS = register("door.iris");
    public static final DeferredHolder<SoundEvent, SoundEvent> DOOR_JAW = register("door.jaw");
    public static final DeferredHolder<SoundEvent, SoundEvent> DOOR_HYDRAULIC = register("door.hydraulic");
    public static final DeferredHolder<SoundEvent, SoundEvent> DOOR_CREAK = register("door.creak");
    public static final DeferredHolder<SoundEvent, SoundEvent> DOOR_CHIME = register("door.chime");
    public static final DeferredHolder<SoundEvent, SoundEvent> DOOR_SPRAY = register("door.spray");
    public static final DeferredHolder<SoundEvent, SoundEvent> DOOR_SERVO = register("door.servo");
    public static final DeferredHolder<SoundEvent, SoundEvent> DOOR_PRY = register("door.pry");
    public static final DeferredHolder<SoundEvent, SoundEvent> DOOR_LATCH = register("door.latch");
    public static final DeferredHolder<SoundEvent, SoundEvent> DOOR_REVOLVE = register("door.revolve");
    public static final DeferredHolder<SoundEvent, SoundEvent> POWER_HUM = register("power.hum");
    public static final DeferredHolder<SoundEvent, SoundEvent> POWER_START = register("power.start");
    public static final DeferredHolder<SoundEvent, SoundEvent> POWER_DOWN = register("power.down");
    public static final DeferredHolder<SoundEvent, SoundEvent> POWER_UP = register("power.up");
    public static final DeferredHolder<SoundEvent, SoundEvent> POWER_SWITCH = register("power.switch");
    public static final DeferredHolder<SoundEvent, SoundEvent> POWER_SPARK = register("power.spark");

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

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(LatexOutbreak.id(name)));
    }

    public static void init(IEventBus modBus) {
        SOUNDS.register(modBus);
    }

    private ModSounds() { }
}
