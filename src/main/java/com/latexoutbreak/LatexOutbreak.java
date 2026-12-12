package com.latexoutbreak;

import com.latexoutbreak.block.ModBlocks;
import com.latexoutbreak.entity.ModEntities;
import com.latexoutbreak.infection.Infection;
import com.latexoutbreak.item.ModItems;
import com.latexoutbreak.network.CallPayload;
import com.latexoutbreak.network.InfectionSyncPayload;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.util.Identifier;
import net.minecraft.world.GameRules;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class LatexOutbreak implements ModInitializer {
    public static final String MOD_ID = "latexoutbreak";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    /** Turn the whole infection mechanic on or off. */
    public static final GameRules.Key<GameRules.BooleanRule> DO_LATEX_INFECTION =
            GameRuleRegistry.register("doLatexInfection", GameRules.Category.MOBS, GameRuleFactory.createBooleanRule(true));
    /** Whether beasts drip goo puddles and puddles slowly spread. */
    public static final GameRules.Key<GameRules.BooleanRule> DO_GOO_SPREAD =
            GameRuleRegistry.register("doGooSpread", GameRules.Category.UPDATES, GameRuleFactory.createBooleanRule(true));

    public static Identifier id(String path) {
        return Identifier.of(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModSounds.init();
        ModBlocks.init();
        ModItems.init();
        ModEntities.init();
        PayloadTypeRegistry.playS2C().register(InfectionSyncPayload.ID, InfectionSyncPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(CallPayload.ID, CallPayload.CODEC);
        Infection.init();
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, env) -> LatexCommand.register(dispatcher));
        LOGGER.info("Latex Outbreak loaded. Watch out for puddles.");
    }
}
