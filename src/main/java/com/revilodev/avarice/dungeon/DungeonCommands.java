package com.revilodev.avarice.dungeon;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class DungeonCommands {
    private DungeonCommands() { }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("dungeon")
                .then(Commands.literal("start").executes(context -> execute(context.getSource(), false)))
                .then(Commands.literal("enter").executes(context -> execute(context.getSource(), false)))
                .then(Commands.literal("end").executes(context -> execute(context.getSource(), true)))
                .then(Commands.literal("exit").executes(context -> execute(context.getSource(), true)))
                .then(Commands.literal("restart").executes(context -> restart(context.getSource()))));
    }

    private static int execute(CommandSourceStack source, boolean end) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        DungeonRunManager manager = DungeonRunManager.get(source.getServer());
        DungeonOperationResult result = end ? manager.endRun(player) : manager.enterRun(player);
        send(source, result);
        return result.success() ? 1 : 0;
    }

    private static int restart(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        DungeonOperationResult result = DungeonRunManager.get(source.getServer()).restartRun(player);
        send(source, result);
        return result.success() ? 1 : 0;
    }

    private static void send(CommandSourceStack source, DungeonOperationResult result) {
        Component message = Component.translatable(result.messageKey(), result.run() == null ? 0 : result.run().currentFloor());
        if (result.success()) source.sendSuccess(() -> message, false);
        else source.sendFailure(message);
    }
}
