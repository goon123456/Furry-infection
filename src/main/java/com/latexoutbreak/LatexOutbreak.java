package com.latexoutbreak;

import com.latexoutbreak.block.ModBlocks;
import com.latexoutbreak.entity.ModEntities;
import com.latexoutbreak.infection.Infection;
import com.latexoutbreak.item.ModItems;
import com.latexoutbreak.network.CallPayload;
import com.latexoutbreak.network.InfectionSyncPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import java.util.function.Consumer;
import net.minecraft.world.level.GameRules;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(LatexOutbreak.MOD_ID)
public class LatexOutbreak {
    public static final String MOD_ID = "latexoutbreak";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    /** Turn the whole infection mechanic on or off. */
    public static final GameRules.Key<GameRules.BooleanValue> DO_LATEX_INFECTION =
            GameRules.register("doLatexInfection", GameRules.Category.MOBS, GameRules.BooleanValue.create(true));
    /** Whether beasts drip goo puddles and puddles slowly spread. */
    public static final GameRules.Key<GameRules.BooleanValue> DO_GOO_SPREAD =
            GameRules.register("doGooSpread", GameRules.Category.UPDATES, GameRules.BooleanValue.create(true));
    /** Whether goo creatures sometimes wreck generators and trip breakers. */
    public static final GameRules.Key<GameRules.BooleanValue> DO_GOO_SABOTAGE =
            GameRules.register("doGooSabotage", GameRules.Category.MOBS, GameRules.BooleanValue.create(true));

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    /** Set by the client entrypoint; the dedicated server ignores infection sync packets. */
    public static Consumer<InfectionSyncPayload> clientSyncHandler = p -> { };
    /** Set by the client entrypoint: starts animations the server asks for. */
    public static Consumer<com.latexoutbreak.network.BeastActionPayload> clientActionHandler = p -> { };

    public LatexOutbreak(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, LatexConfig.SPEC);
        ModSounds.init(modBus);
        ModBlocks.init(modBus);
        ModItems.init(modBus);
        ModEntities.init(modBus);
        Infection.init(modBus);
        com.latexoutbreak.ability.StrainAbilities.init();
        com.latexoutbreak.entity.Rivalry.init();
        Noise.init();
        com.latexoutbreak.worldgen.ModFeatures.init(modBus);
        com.latexoutbreak.lab.LabRegistry.init(modBus);
        com.latexoutbreak.research.ResearchRegistry.init(modBus);
        com.latexoutbreak.facility.FacilityRegistry.init(modBus);
        com.latexoutbreak.facility.VentCrawl.init();
        com.latexoutbreak.security.SecurityRegistry.init(modBus);
        com.latexoutbreak.gas.GasRegistry.init(modBus);
        com.latexoutbreak.power.PowerRegistry.init(modBus);
        Balance.init();
        modBus.addListener(LatexOutbreak::registerPayloads);
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> LatexCommand.register(e.getDispatcher()));
        LOGGER.info("Latex Outbreak loaded. Watch out for puddles.");
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("5");
        registrar.playToClient(InfectionSyncPayload.ID, InfectionSyncPayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> clientSyncHandler.accept(payload)));
        registrar.playToClient(com.latexoutbreak.network.BeastActionPayload.ID, com.latexoutbreak.network.BeastActionPayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> clientActionHandler.accept(payload)));
        registrar.playToServer(com.latexoutbreak.network.EmotePayload.ID, com.latexoutbreak.network.EmotePayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer player) com.latexoutbreak.anim.BeastActions.emote(player, payload.action());
                }));
        registrar.playToServer(com.latexoutbreak.network.KeypadPayload.ID, com.latexoutbreak.network.KeypadPayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer player) com.latexoutbreak.security.KeypadBlock.submit(player, payload.pos(), payload.code());
                }));
        registrar.playToServer(com.latexoutbreak.network.ConsoleActionPayload.ID, com.latexoutbreak.network.ConsoleActionPayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer player) com.latexoutbreak.security.ConsoleBlock.handleAction(player, payload.pos(), payload.action());
                }));
        registrar.playToClient(com.latexoutbreak.network.ConsoleStatusPayload.ID, com.latexoutbreak.network.ConsoleStatusPayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> com.latexoutbreak.network.ConsoleStatusPayload.handler.accept(payload)));
        registrar.playToServer(CallPayload.ID, CallPayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer player) Infection.call(player);
                }));
    }
}
