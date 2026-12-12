package com.latexoutbreak;

import com.latexoutbreak.infection.Infection;
import com.latexoutbreak.infection.InfectionData;
import com.latexoutbreak.infection.Strain;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.Collection;

/**
 * /latex status [player]
 * /latex infect &lt;players&gt; &lt;strain&gt; &lt;amount&gt;
 * /latex transform &lt;players&gt; &lt;strain&gt;
 * /latex cure &lt;players&gt;
 */
public final class LatexCommand {
    private static final SimpleCommandExceptionType BAD_STRAIN =
            new SimpleCommandExceptionType(Text.translatable("commands.latexoutbreak.bad_strain"));

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("latex")
                .then(CommandManager.literal("status")
                        .executes(ctx -> status(ctx.getSource(), ctx.getSource().getPlayerOrThrow()))
                        .then(CommandManager.argument("player", EntityArgumentType.player())
                                .executes(ctx -> status(ctx.getSource(), EntityArgumentType.getPlayer(ctx, "player")))))
                .then(CommandManager.literal("infect").requires(s -> s.hasPermissionLevel(2))
                        .then(CommandManager.argument("players", EntityArgumentType.players())
                                .then(strainArg()
                                        .then(CommandManager.argument("amount", IntegerArgumentType.integer(1, 100))
                                                .executes(ctx -> {
                                                    Strain strain = strain(ctx);
                                                    int amount = IntegerArgumentType.getInteger(ctx, "amount");
                                                    Collection<ServerPlayerEntity> players = EntityArgumentType.getPlayers(ctx, "players");
                                                    for (ServerPlayerEntity p : players) {
                                                        InfectionData d = Infection.get(p);
                                                        if (d.transformed()) continue;
                                                        Infection.set(p, d.withImmunity(0).withStrain(strain));
                                                        Infection.infect(p, strain, amount);
                                                    }
                                                    ctx.getSource().sendFeedback(() -> Text.translatable("commands.latexoutbreak.infect", players.size()), true);
                                                    return players.size();
                                                })))))
                .then(CommandManager.literal("transform").requires(s -> s.hasPermissionLevel(2))
                        .then(CommandManager.argument("players", EntityArgumentType.players())
                                .then(strainArg().executes(ctx -> {
                                    Strain strain = strain(ctx);
                                    Collection<ServerPlayerEntity> players = EntityArgumentType.getPlayers(ctx, "players");
                                    for (ServerPlayerEntity p : players) Infection.transform(p, strain);
                                    ctx.getSource().sendFeedback(() -> Text.translatable("commands.latexoutbreak.transform", players.size()), true);
                                    return players.size();
                                }))))
                .then(CommandManager.literal("cure").requires(s -> s.hasPermissionLevel(2))
                        .then(CommandManager.argument("players", EntityArgumentType.players())
                                .executes(ctx -> {
                                    Collection<ServerPlayerEntity> players = EntityArgumentType.getPlayers(ctx, "players");
                                    for (ServerPlayerEntity p : players) Infection.cure(p);
                                    ctx.getSource().sendFeedback(() -> Text.translatable("commands.latexoutbreak.cure", players.size()), true);
                                    return players.size();
                                }))));
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<ServerCommandSource, String> strainArg() {
        return CommandManager.argument("strain", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    for (Strain s : Strain.values()) if (s != Strain.NONE) builder.suggest(s.id());
                    return builder.buildFuture();
                });
    }

    private static Strain strain(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        Strain s = Strain.byId(StringArgumentType.getString(ctx, "strain"));
        if (s == Strain.NONE) throw BAD_STRAIN.create();
        return s;
    }

    private static int status(ServerCommandSource source, ServerPlayerEntity player) {
        InfectionData d = Infection.get(player);
        Text msg;
        if (d.transformed()) msg = Text.translatable("commands.latexoutbreak.status.transformed", player.getDisplayName(),
                Text.translatable("strain.latexoutbreak." + d.strain().id()));
        else if (d.progress() > 0) msg = Text.translatable("commands.latexoutbreak.status.infected", player.getDisplayName(),
                d.progress(), Text.translatable("strain.latexoutbreak." + d.strain().id()));
        else msg = Text.translatable("commands.latexoutbreak.status.clean", player.getDisplayName(), d.immunity() / 20);
        source.sendFeedback(() -> msg, false);
        return d.progress();
    }

    private LatexCommand() { }
}
