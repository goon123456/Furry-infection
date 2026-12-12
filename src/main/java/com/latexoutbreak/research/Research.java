package com.latexoutbreak.research;

import com.latexoutbreak.LatexConfig;
import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.infection.Infection;
import com.latexoutbreak.infection.Strain;
import com.mojang.serialization.Codec;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Per-player research. Studying samples of a strain at a Research Table unlocks recipes: that strain's cure, then the
 * Immunity Serum and the Hazmat Suit once enough strains are known. Locked recipes simply give no result in a crafting
 * grid (see the crafting mixin).
 */
public final class Research {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, LatexOutbreak.MOD_ID);

    /** Samples studied per strain id. Kept through death. */
    public static final Supplier<AttachmentType<Map<String, Integer>>> DATA = ATTACHMENTS.register("research",
            () -> AttachmentType.<Map<String, Integer>>builder(() -> new HashMap<>())
                    .serialize(Codec.unboundedMap(Codec.STRING, Codec.INT).xmap(HashMap::new, m -> m))
                    .copyOnDeath().build());

    /** What a gated recipe needs. */
    public sealed interface Requirement permits StrainKnown, StrainCount { }
    public record StrainKnown(Strain strain) implements Requirement { }
    public record StrainCount(Supplier<Integer> count, String unlockKey) implements Requirement { }

    private static final Map<ResourceLocation, Requirement> GATED = new HashMap<>();
    private static final List<ResourceLocation> HAZMAT = new ArrayList<>();
    private static final ResourceLocation IMMUNITY = LatexOutbreak.id("immunity_serum");

    static {
        for (Strain s : Strain.values()) {
            if (s != Strain.NONE) GATED.put(cureRecipe(s), new StrainKnown(s));
        }
        GATED.put(IMMUNITY, new StrainCount(LatexConfig.IMMUNITY_SERUM_STRAINS::get, "immunity_serum"));
        for (String piece : new String[]{"helmet", "chestplate", "leggings", "boots"}) {
            ResourceLocation id = LatexOutbreak.id("hazmat_" + piece);
            HAZMAT.add(id);
            GATED.put(id, new StrainCount(LatexConfig.HAZMAT_STRAINS::get, "hazmat"));
        }
    }

    public static ResourceLocation cureRecipe(Strain strain) {
        return LatexOutbreak.id("strain_cure_" + strain.id());
    }

    // ---- queries ------------------------------------------------------------------------------

    public static int samples(Player player, Strain strain) {
        return player.getData(DATA).getOrDefault(strain.id(), 0);
    }

    public static boolean knows(Player player, Strain strain) {
        return samples(player, strain) >= LatexConfig.RESEARCH_SAMPLES.get();
    }

    public static int known(Player player) {
        int n = 0;
        for (Strain s : Strain.values()) if (s != Strain.NONE && knows(player, s)) n++;
        return n;
    }

    public static boolean meets(Player player, Requirement req) {
        return switch (req) {
            case StrainKnown k -> knows(player, k.strain());
            case StrainCount c -> known(player) >= c.count().get();
        };
    }

    /** True unless the recipe is gated behind research this player hasn't done. Creative players skip research. */
    public static boolean canCraft(Player player, RecipeHolder<?> recipe) {
        if (recipe == null || player == null || player.isCreative()) return true;
        Requirement req = GATED.get(recipe.id());
        return req == null || meets(player, req);
    }

    // ---- changes ------------------------------------------------------------------------------

    /**
     * Adds one studied sample. Returns false if the strain was already fully researched (the sample isn't used).
     * Announces completed strains and newly unlocked recipes.
     */
    public static boolean study(ServerPlayer player, Strain strain) {
        int needed = LatexConfig.RESEARCH_SAMPLES.get();
        int have = samples(player, strain);
        if (have >= needed) return false;
        int knownBefore = known(player);
        Map<String, Integer> data = new HashMap<>(player.getData(DATA));
        data.put(strain.id(), have + 1);
        player.setData(DATA, data);

        Component name = Infection.strainName(strain).copy().withStyle(strain.color());
        if (have + 1 < needed) {
            player.displayClientMessage(Component.translatable("message.latexoutbreak.research.progress", name, have + 1, needed)
                    .withStyle(ChatFormatting.AQUA), true);
            return true;
        }
        player.displayClientMessage(Component.translatable("message.latexoutbreak.research.complete", name)
                .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD), false);
        player.displayClientMessage(Component.translatable("message.latexoutbreak.research.unlock_cure", name)
                .withStyle(ChatFormatting.GREEN), false);
        unlockRecipes(player);
        int knownNow = known(player);
        announceMilestone(player, knownBefore, knownNow, LatexConfig.IMMUNITY_SERUM_STRAINS.get(), "immunity_serum");
        announceMilestone(player, knownBefore, knownNow, LatexConfig.HAZMAT_STRAINS.get(), "hazmat");
        return true;
    }

    private static void announceMilestone(ServerPlayer player, int before, int now, int needed, String key) {
        if (before < needed && now >= needed) {
            player.displayClientMessage(Component.translatable("message.latexoutbreak.research.unlock_" + key)
                    .withStyle(ChatFormatting.GREEN), false);
        }
    }

    /** Puts every recipe this player has unlocked into their recipe book. */
    public static void unlockRecipes(ServerPlayer player) {
        List<ResourceLocation> ids = new ArrayList<>();
        GATED.forEach((id, req) -> { if (meets(player, req)) ids.add(id); });
        player.awardRecipesByKey(ids);
    }

    /** Op command helper: researches every strain. */
    public static void learnAll(ServerPlayer player) {
        Map<String, Integer> data = new HashMap<>();
        for (Strain s : Strain.values()) if (s != Strain.NONE) data.put(s.id(), LatexConfig.RESEARCH_SAMPLES.get());
        player.setData(DATA, data);
        unlockRecipes(player);
    }

    public static void forget(ServerPlayer player) {
        player.setData(DATA, new HashMap<>());
    }

    /** Chat lines describing a player's research, for the table and /latex research. */
    public static List<Component> report(Player player) {
        List<Component> lines = new ArrayList<>();
        int needed = LatexConfig.RESEARCH_SAMPLES.get();
        lines.add(Component.translatable("message.latexoutbreak.research.header", known(player), Strain.values().length - 1)
                .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
        Map<Strain, Integer> per = new EnumMap<>(Strain.class);
        for (Strain s : Strain.values()) if (s != Strain.NONE) per.put(s, samples(player, s));
        MutableComponent row = Component.empty();
        boolean first = true;
        for (var e : per.entrySet()) {
            if (!first) row.append(Component.literal("  "));
            first = false;
            int n = Math.min(e.getValue(), needed);
            Component name = Infection.strainName(e.getKey());
            row.append(n >= needed
                    ? Component.literal("✔ ").append(name).withStyle(ChatFormatting.GREEN)
                    : name.copy().append(" " + n + "/" + needed).withStyle(n > 0 ? ChatFormatting.YELLOW : ChatFormatting.DARK_GRAY));
        }
        lines.add(row);
        lines.add(milestone(player, LatexConfig.IMMUNITY_SERUM_STRAINS.get(), "immunity_serum"));
        lines.add(milestone(player, LatexConfig.HAZMAT_STRAINS.get(), "hazmat"));
        return lines;
    }

    private static Component milestone(Player player, int needed, String key) {
        boolean done = known(player) >= needed;
        return Component.translatable("message.latexoutbreak.research.milestone." + key, needed)
                .withStyle(done ? ChatFormatting.GREEN : ChatFormatting.GRAY);
    }

    public static void init(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
    }

    private Research() { }
}
