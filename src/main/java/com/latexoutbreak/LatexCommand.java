package com.latexoutbreak;

import com.latexoutbreak.infection.Infection;
import com.latexoutbreak.infection.InfectionData;
import com.latexoutbreak.infection.Strain;
import com.latexoutbreak.research.Research;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import java.util.Collection;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * /latex status [player]
 * /latex infect &lt;players&gt; &lt;strain&gt; &lt;amount&gt;
 * /latex transform &lt;players&gt; &lt;strain&gt;
 * /latex cure &lt;players&gt;
 * /latex research [player] | grant &lt;players&gt; | reset &lt;players&gt;
 */
public final class LatexCommand {
    private static final SimpleCommandExceptionType BAD_STRAIN =
            new SimpleCommandExceptionType(Component.translatable("commands.latexoutbreak.bad_strain"));

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("latex")
                .then(Commands.literal("status")
                        .executes(ctx -> status(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> status(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                .then(Commands.literal("infect").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("players", EntityArgument.players())
                                .then(strainArg()
                                        .then(Commands.argument("amount", IntegerArgumentType.integer(1, 100))
                                                .executes(ctx -> {
                                                    Strain strain = strain(ctx);
                                                    int amount = IntegerArgumentType.getInteger(ctx, "amount");
                                                    Collection<ServerPlayer> players = EntityArgument.getPlayers(ctx, "players");
                                                    for (ServerPlayer p : players) {
                                                        InfectionData d = Infection.get(p);
                                                        if (d.transformed()) continue;
                                                        Infection.set(p, d.withImmunity(0).withStrain(strain));
                                                        Infection.infect(p, strain, amount, Infection.Source.INJECTION);
                                                    }
                                                    ctx.getSource().sendSuccess(() -> Component.translatable("commands.latexoutbreak.infect", players.size()), true);
                                                    return players.size();
                                                })))))
                .then(Commands.literal("transform").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("players", EntityArgument.players())
                                .then(strainArg().executes(ctx -> transform(ctx, Strain.NONE))
                                        // A second strain makes a hybrid: /latex transform @s dark fox
                                        .then(Commands.argument("hybrid", StringArgumentType.word())
                                                .suggests((ctx, builder) -> {
                                                    for (Strain s : Strain.values()) if (s != Strain.NONE) builder.suggest(s.id());
                                                    return builder.buildFuture();
                                                })
                                                .executes(ctx -> {
                                                    Strain hybrid = Strain.byId(StringArgumentType.getString(ctx, "hybrid"));
                                                    if (hybrid == Strain.NONE) throw BAD_STRAIN.create();
                                                    return transform(ctx, hybrid);
                                                })))))
                .then(Commands.literal("research")
                        .executes(ctx -> research(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> research(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"))))
                        .then(Commands.literal("grant").requires(s -> s.hasPermission(2))
                                .then(Commands.argument("players", EntityArgument.players())
                                        .executes(ctx -> {
                                            Collection<ServerPlayer> players = EntityArgument.getPlayers(ctx, "players");
                                            for (ServerPlayer p : players) Research.learnAll(p);
                                            ctx.getSource().sendSuccess(() -> Component.translatable("commands.latexoutbreak.research.grant", players.size()), true);
                                            return players.size();
                                        })))
                        .then(Commands.literal("reset").requires(s -> s.hasPermission(2))
                                .then(Commands.argument("players", EntityArgument.players())
                                        .executes(ctx -> {
                                            Collection<ServerPlayer> players = EntityArgument.getPlayers(ctx, "players");
                                            for (ServerPlayer p : players) Research.forget(p);
                                            ctx.getSource().sendSuccess(() -> Component.translatable("commands.latexoutbreak.research.reset", players.size()), true);
                                            return players.size();
                                        }))))
                .then(Commands.literal("cure").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("players", EntityArgument.players())
                                .executes(ctx -> {
                                    Collection<ServerPlayer> players = EntityArgument.getPlayers(ctx, "players");
                                    for (ServerPlayer p : players) Infection.cure(p);
                                    ctx.getSource().sendSuccess(() -> Component.translatable("commands.latexoutbreak.cure", players.size()), true);
                                    return players.size();
                                }))));
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, String> strainArg() {
        return Commands.argument("strain", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    for (Strain s : Strain.values()) if (s != Strain.NONE) builder.suggest(s.id());
                    return builder.buildFuture();
                });
    }

    private static Strain strain(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Strain s = Strain.byId(StringArgumentType.getString(ctx, "strain"));
        if (s == Strain.NONE) throw BAD_STRAIN.create();
        return s;
    }

    private static int transform(CommandContext<CommandSourceStack> ctx, Strain hybrid) throws CommandSyntaxException {
        Strain strain = strain(ctx);
        Collection<ServerPlayer> players = EntityArgument.getPlayers(ctx, "players");
        for (ServerPlayer p : players) Infection.transform(p, strain, hybrid);
        ctx.getSource().sendSuccess(() -> Component.translatable("commands.latexoutbreak.transform", players.size()), true);
        return players.size();
    }

    private static int research(CommandSourceStack source, ServerPlayer player) {
        source.sendSuccess(() -> player.getDisplayName().copy().append(":"), false);
        for (Component line : Research.report(player)) source.sendSuccess(() -> line, false);
        return Research.known(player);
    }

    private static int status(CommandSourceStack source, ServerPlayer player) {
        InfectionData d = Infection.get(player);
        Component msg;
        if (d.transformed()) msg = Component.translatable("commands.latexoutbreak.status.transformed", player.getDisplayName(),
                Infection.formName(d.strain(), d.hybrid()));
        else if (d.progress() > 0) msg = Component.translatable("commands.latexoutbreak.status.infected", player.getDisplayName(),
                d.progress(), Infection.formName(d.strain(), d.hybrid()));
        else msg = Component.translatable("commands.latexoutbreak.status.clean", player.getDisplayName(), d.immunity() / 20);
        source.sendSuccess(() -> msg, false);
        return d.progress();
    }

    private LatexCommand() { }
}
