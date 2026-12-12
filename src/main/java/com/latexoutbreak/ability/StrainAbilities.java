package com.latexoutbreak.ability;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.infection.Infection;
import com.latexoutbreak.infection.Strain;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Movement abilities of transformed players. These run on both sides every tick: the client moves its own player,
 * so anything that changes how a player moves has to happen there too.
 *
 * <ul>
 *   <li>Sharks and squids swim much faster.</li>
 *   <li>Deer jump about three blocks high and land softly.</li>
 *   <li>Snakes climb straight up walls (hold sneak to cling in place) and step up full blocks.</li>
 *   <li>Tigers get a burst of extra speed while sprinting.</li>
 *   <li>Bats and dragons glide (see Infection#tickGlide); foxes always land on their feet.</li>
 * </ul>
 * Hybrids get the abilities of both of their strains.
 */
public final class StrainAbilities {
    private record Ability(Strain strain, Holder<Attribute> attribute, ResourceLocation id, double amount, Operation op) {
        AttributeModifier modifier() { return new AttributeModifier(id, amount, op); }
    }

    private static final List<Ability> ABILITIES = List.of(
            new Ability(Strain.SHARK, NeoForgeMod.SWIM_SPEED, LatexOutbreak.id("shark_swim"), 1.2, Operation.ADD_MULTIPLIED_BASE),
            new Ability(Strain.SQUID, NeoForgeMod.SWIM_SPEED, LatexOutbreak.id("squid_swim"), 0.7, Operation.ADD_MULTIPLIED_BASE),
            new Ability(Strain.DEER, Attributes.JUMP_STRENGTH, LatexOutbreak.id("deer_jump"), 0.27, Operation.ADD_VALUE),
            new Ability(Strain.DEER, Attributes.SAFE_FALL_DISTANCE, LatexOutbreak.id("deer_landing"), 5.0, Operation.ADD_VALUE),
            new Ability(Strain.SNAKE, Attributes.STEP_HEIGHT, LatexOutbreak.id("snake_step"), 0.5, Operation.ADD_VALUE),
            new Ability(Strain.BAT, Attributes.SAFE_FALL_DISTANCE, LatexOutbreak.id("bat_landing"), 4.0, Operation.ADD_VALUE),
            new Ability(Strain.DRAGON, Attributes.SAFE_FALL_DISTANCE, LatexOutbreak.id("dragon_landing"), 4.0, Operation.ADD_VALUE));

    private static final ResourceLocation TIGER_SPRINT = LatexOutbreak.id("tiger_sprint");
    private static final double CLIMB_SPEED = 0.2;

    public static void init() {
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Pre e) -> tick(e.getEntity()));
    }

    private static void tick(Player player) {
        for (Ability a : ABILITIES) {
            set(player, a.attribute(), a.id(), Infection.hasForm(player, a.strain()) ? a.modifier() : null);
        }

        boolean tiger = Infection.hasForm(player, Strain.TIGER);
        set(player, Attributes.MOVEMENT_SPEED, TIGER_SPRINT, tiger && player.isSprinting()
                ? new AttributeModifier(TIGER_SPRINT, 0.35, Operation.ADD_MULTIPLIED_TOTAL) : null);

        if (Infection.hasForm(player, Strain.SNAKE)) climb(player);
    }

    /** Snakes slither up any wall they push against. */
    private static void climb(Player player) {
        if (!player.horizontalCollision || player.isSpectator() || player.getAbilities().flying || player.isInWater()) return;
        player.resetFallDistance();
        if (!player.isLocalPlayer()) return; // the client owns its player's motion
        Vec3 v = player.getDeltaMovement();
        double y = player.isShiftKeyDown() ? Math.max(v.y, 0.0) : Math.max(v.y, CLIMB_SPEED);
        player.setDeltaMovement(v.x, y, v.z);
    }

    private static void set(Player player, Holder<Attribute> attribute, ResourceLocation id, AttributeModifier wanted) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) return;
        AttributeModifier current = instance.getModifier(id);
        if (wanted == null) {
            if (current != null) instance.removeModifier(id);
        } else if (current == null) {
            instance.addTransientModifier(wanted);
        }
    }

    private StrainAbilities() { }
}
