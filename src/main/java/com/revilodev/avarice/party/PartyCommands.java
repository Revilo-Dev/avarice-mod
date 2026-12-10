package com.revilodev.avarice.party;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class PartyCommands {
    private PartyCommands() { }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("party")
                .executes(context -> status(context.getSource()))
                .then(Commands.literal("create").then(Commands.argument("name", StringArgumentType.greedyString())
                        .executes(context -> create(context.getSource(), StringArgumentType.getString(context, "name")))))
                .then(Commands.argument("name", StringArgumentType.greedyString())
                        .executes(context -> create(context.getSource(), StringArgumentType.getString(context, "name"))))
                .then(Commands.literal("invite").then(Commands.argument("player", EntityArgument.player())
                        .executes(context -> invite(context.getSource(), EntityArgument.getPlayer(context, "player")))))
                .then(Commands.literal("accept").executes(context -> action(context.getSource(), PartyManager.accept(player(context.getSource())), "Joined party.", "No valid party invite.")))
                .then(Commands.literal("decline").executes(context -> action(context.getSource(), PartyManager.decline(player(context.getSource())), "Party invite declined.", "No pending party invite.")))
                .then(Commands.literal("leave").executes(context -> action(context.getSource(), PartyManager.leave(player(context.getSource())), "Left party.", "You cannot leave this party or are not in one.")))
                .then(Commands.literal("disband").executes(context -> action(context.getSource(), PartyManager.disband(player(context.getSource())), "Party disbanded.", "Only the party leader can disband the party."))));
    }

    private static int status(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        source.sendSuccess(() -> PartyManager.status(player), false);
        return 1;
    }

    private static int create(CommandSourceStack source, String name) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        boolean created = PartyManager.create(source.getPlayerOrException(), name);
        if (created) source.sendSuccess(() -> Component.literal("Party created."), false);
        else source.sendFailure(Component.literal("Unable to create party."));
        return created ? 1 : 0;
    }

    private static int invite(CommandSourceStack source, ServerPlayer target) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        boolean invited = PartyManager.invite(source.getPlayerOrException(), target);
        if (invited) source.sendSuccess(() -> Component.literal("Party invitation sent."), false);
        else source.sendFailure(Component.literal("Only a party leader can invite players."));
        return invited ? 1 : 0;
    }

    private static int action(CommandSourceStack source, boolean success, String yes, String no) {
        if (success) source.sendSuccess(() -> Component.literal(yes), false);
        else source.sendFailure(Component.literal(no));
        return success ? 1 : 0;
    }

    private static ServerPlayer player(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        return source.getPlayerOrException();
    }
}
