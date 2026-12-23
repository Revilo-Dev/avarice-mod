package com.revilodev.avarice.devtools;

import com.mojang.brigadier.arguments.*;
import com.revilodev.avarice.knowledge.*;
import com.revilodev.avarice.dungeon.*;
import com.revilodev.avarice.world.*;
import com.revilodev.avarice.network.DebugPayload;
import java.util.*;
import net.minecraft.commands.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = "avarice")
public final class Debug {
    private static boolean enabled;
    private Debug() { }
    public static boolean active() { return enabled; }
    public static boolean enabled(CommandSourceStack source) { return enabled && allowed(source); }
    public static void logging(boolean debug) {
        org.apache.logging.log4j.core.config.Configurator.setLevel("net.revilodev.aura", debug ? org.apache.logging.log4j.Level.DEBUG : org.apache.logging.log4j.Level.ERROR);
    }
    public static boolean allowed(CommandSourceStack source) { return Commands.hasPermission(Commands.LEVEL_GAMEMASTERS).test(source); }
    public static void sync(ServerPlayer player) { PacketDistributor.sendToPlayer(player, new DebugPayload(enabled && allowed(player.createCommandSourceStack()))); }
    @SubscribeEvent public static void login(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sync(player);
    }
    @SubscribeEvent public static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event) { enabled = false; logging(false); }
    @SubscribeEvent public static void commands(RegisterCommandsEvent event) {
        var root = Commands.literal("debug").requires(Debug::allowed)
                .then(Commands.literal("enable").executes(c -> toggle(c.getSource(), true))
                        .then(Commands.argument("enabled", BoolArgumentType.bool()).executes(c -> toggle(c.getSource(), BoolArgumentType.getBool(c, "enabled")))))
                .then(Commands.literal("disable").executes(c -> toggle(c.getSource(), false)));
        var knowledge = Commands.literal("knowledge").requires(s -> enabled);
        knowledge.then(Commands.literal("points").executes(c -> {
            var player = c.getSource().getPlayerOrException();
            c.getSource().sendSuccess(() -> Component.literal("Knowledge points: " + KnowledgeData.get(player).progress(player).points()), false); return 1;
        }).then(Commands.argument("amount", IntegerArgumentType.integer(0)).executes(c -> edit(c.getSource(), "points", Integer.toString(IntegerArgumentType.getInteger(c, "amount"))))));
        knowledge.then(Commands.literal("learn").then(Commands.literal("all").executes(c -> edit(c.getSource(), "all", "")))
                .then(Commands.argument("id", net.minecraft.commands.arguments.IdentifierArgument.id()).suggests((c, builder) -> SharedSuggestionProvider.suggestResource(Knowledge.get(c.getSource().getServer()).entries().stream().map(entry -> net.minecraft.resources.Identifier.parse(entry.id())), builder)).executes(c -> edit(c.getSource(), "learn", net.minecraft.commands.arguments.IdentifierArgument.getId(c, "id").toString()))));
        knowledge.then(Commands.literal("reset").executes(c -> edit(c.getSource(), "reset", "")));
        root.then(knowledge);
        var travel = Commands.literal("travel").requires(s -> enabled);
        for (String action : List.of("abyss", "build", "dungeon", "new", "loadout")) travel.then(Commands.literal(action).executes(c -> travel(c.getSource(), action)));
        root.then(travel);
        event.getDispatcher().register(Commands.literal("avarice").then(root));
    }
    private static int toggle(CommandSourceStack source, boolean value) {
        enabled = value; logging(value);
        for (var player : source.getServer().getPlayerList().getPlayers()) {
            sync(player);
            source.getServer().getCommands().sendCommands(player);
        }
        source.sendSuccess(() -> Component.literal("Avarice debug " + (value ? "enabled" : "disabled")), false); return 1;
    }
    private static int edit(CommandSourceStack source, String action, String value) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var player = source.getPlayerOrException();
        var data = KnowledgeData.get(player); var old = data.progress(player);
        var unlocked = new HashSet<>(old.unlocked()); int points = old.points();
        var definitions = Knowledge.get(source.getServer());
        if (action.equals("points")) points = (int)Math.min(Integer.MAX_VALUE, (long)points + Integer.parseInt(value));
        else if (action.equals("reset")) { points = 0; unlocked.clear(); }
        else if (action.equals("all")) for (var entry : definitions.entries()) unlocked.add(entry.id());
        else {
            if (definitions.find(value) == null) { source.sendFailure(Component.literal("Unknown knowledge: " + value)); return 0; }
            learn(value, definitions, unlocked);
        }
        data.debug(player, new KnowledgeData.Progress(points, unlocked)); return 1;
    }
    private static void learn(String id, Knowledge definitions, Set<String> unlocked) {
        if (!unlocked.add(id)) return;
        var entry = definitions.find(id);
        for (String prerequisite : entry.requires()) learn(prerequisite, definitions, unlocked);
        if (!entry.teaches().isEmpty()) learn(entry.teaches(), definitions, unlocked);
    }
    private static int travel(CommandSourceStack source, String action) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var player = source.getPlayerOrException(); var manager = DungeonRunManager.get(source.getServer());
        player.closeContainer();
        if (action.equals("abyss")) return result(source, manager.enterAbyss(player));
        if (action.equals("build")) {
            var target = source.getServer().getLevel(ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, Identifier.parse("avarice:build_world")));
            if (target == null) { source.sendFailure(Component.literal("Build world unavailable restart after installing the dimension")); return 0; }
            var leave = manager.enterAbyss(player); if (!leave.success()) return result(source, leave);
            if (!StructureWorld.returnToSpawn(player, target)) return 0;
            player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            try { StructureWorld.refresh(target, player, false); } catch (Exception error) { source.sendFailure(Component.literal(error.getMessage())); return 0; }
            return 1;
        }
        if (!action.equals("new") && !action.equals("loadout") && player.level().dimension().equals(AvariceDimensions.DUNGEON)) { manager.openSelectionMenu(player); return 1; }
        var leave = manager.enterAbyss(player); if (!leave.success()) return result(source, leave);
        if (action.equals("loadout")) com.revilodev.avarice.persistence.PlayerDataStore.get(source.getServer()).setRetainedLoadout(player.getUUID(), "");
        if (action.equals("new") || action.equals("loadout")) LoadoutPresetRegistry.clearDungeonEquipment(player);
        return result(source, manager.startRun(player));
    }
    private static int result(CommandSourceStack source, DungeonOperationResult result) {
        if (!result.success()) source.sendFailure(Component.translatable(result.messageKey()));
        return result.success() ? 1 : 0;
    }
}
