package com.revilodev.avarice.devtools;

import com.mojang.brigadier.builder.*;
import net.minecraft.commands.*;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundCommandsPacket;
import net.minecraft.server.level.ServerPlayer;

public final class AutocompleteChecks {
    private AutocompleteChecks() { }
    private static void require(boolean condition, String message) { if (!condition) throw new IllegalStateException(message); }
    public static void check(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        var player = new ServerPlayer(server, helper.getLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "dev-check"), net.minecraft.server.level.ClientInformation.createDefault()) {
            @Override public net.minecraft.server.permissions.PermissionSet permissions() { return net.minecraft.server.permissions.PermissionSet.ALL_PERMISSIONS; }
        };
        var packets = new java.util.concurrent.atomic.AtomicReference<ClientboundCommandsPacket>();
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        var channel = new io.netty.channel.embedded.EmbeddedChannel(connection);
        new net.minecraft.server.network.ServerGamePacketListenerImpl(server, connection, player, net.minecraft.server.network.CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet) { if (packet instanceof ClientboundCommandsPacket commands) packets.set(commands); }
        };
        var previous = System.getProperty("avarice.devtools");
        var source = server.createCommandSourceStack().withEntity(player);
        var dispatcher = server.getCommands().getDispatcher();
        var context = CommandBuildContext.simple(helper.getLevel().registryAccess(), net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS);
        var builder = new ClientboundCommandsPacket.NodeBuilder<CommandSourceStack>() {
            public ArgumentBuilder<CommandSourceStack, ?> createLiteral(String name) { return LiteralArgumentBuilder.literal(name); }
            public ArgumentBuilder<CommandSourceStack, ?> createArgument(String name, com.mojang.brigadier.arguments.ArgumentType<?> type, net.minecraft.resources.Identifier suggestion) { return RequiredArgumentBuilder.argument(name, type); }
            public ArgumentBuilder<CommandSourceStack, ?> configure(ArgumentBuilder<CommandSourceStack, ?> node, boolean executable, boolean restricted) { return executable ? node.executes(c -> 1) : node; }
        };
        java.util.List<ServerPlayer> online;
        try {
            var field = net.minecraft.server.players.PlayerList.class.getDeclaredField("players");
            field.setAccessible(true);
            online = (java.util.List<ServerPlayer>)field.get(server.getPlayerList());
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("cannot attach test player", error); }
        online.add(player);
        try {
            System.setProperty("avarice.devtools", "false");
            dispatcher.execute("avarice debug disable", source);
            require(packets.get() != null, "disabling debug did not resend autocomplete");
            require(packets.get().getRoot(context, builder).getChild("avarice").getChild("dev") == null, "dev commands visible while disabled");
            packets.set(null);
            dispatcher.execute("avarice debug enable", source);
            require(packets.get() != null, "enabling debug did not resend autocomplete");
            var root = packets.get().getRoot(context, builder);
            var dev = root.getChild("avarice").getChild("dev");
            require(dev != null && dev.getChild("dungeon") != null && dev.getChild("structure") != null, "dev commands missing from client autocomplete");
            require(dev.getChild("dungeon").getChild("save").getChild("all") != null, "bulk save missing from autocomplete");
            require(com.revilodev.avarice.room.RoomAuthoring.enabled(player), "debug enabled but authoring remained blocked");
            packets.set(null);
            dispatcher.execute("avarice debug disable", source);
            require(packets.get() != null && packets.get().getRoot(context, builder).getChild("avarice").getChild("dev") == null, "disabling debug did not hide autocomplete");
        } catch (Exception error) { throw new IllegalStateException(error); }
        finally {
            online.remove(player);
            Debug.stopped(new net.neoforged.neoforge.event.server.ServerStoppedEvent(server));
            if (previous == null) System.clearProperty("avarice.devtools"); else System.setProperty("avarice.devtools", previous);
            channel.finishAndReleaseAll();
        }
        helper.succeed();
    }
}
