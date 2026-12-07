package com.revilodev.avarice.room;

import java.util.Map;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

public final class RoomAuthoring {
    private static final Map<UUID, Session> SESSIONS = new ConcurrentHashMap<>();

    private RoomAuthoring() { }

    public static void selectFirst(ServerPlayer player, BlockPos pos) {
        session(player).first = pos.immutable();
        sync(player, false);
        player.sendSystemMessage(Component.literal("Room selection first corner: " + pos.toShortString()));
        report(player);
    }

    public static void selectSecond(ServerPlayer player, BlockPos pos) {
        session(player).second = pos.immutable();
        sync(player, false);
        player.sendSystemMessage(Component.literal("Room selection opposite corner: " + pos.toShortString()));
        report(player);
    }

    public static Selection selection(ServerPlayer player) {
        Session session = session(player);
        return session.first == null || session.second == null ? null : new Selection(session.first, session.second);
    }

    public static void clear(ServerPlayer player) {
        SESSIONS.remove(player.getUUID());
        PacketDistributor.sendToPlayer(player, new com.revilodev.avarice.network.RoomSelectionPayload(BlockPos.ZERO, BlockPos.ZERO, true));
        player.sendSystemMessage(Component.literal("Room selection cleared."));
    }

    public static void report(ServerPlayer player) {
        Selection selection = selection(player);
        if (selection == null) return;
        player.sendSystemMessage(Component.literal("Selection " + selection.min().toShortString() + " to " + selection.max().toShortString()
                + " | " + selection.widthLong() + "x" + selection.heightLong() + "x" + selection.depthLong()
                + " | volume " + selection.volume()));
    }

    public static void activateController(ServerPlayer player, BlockPos pos) {
        session(player).controller = pos.immutable();
        player.sendSystemMessage(Component.literal("Room controller selected at " + pos.toShortString()));
    }

    public static void activateMarker(ServerPlayer player, BlockPos pos) {
        Session session = session(player);
        session.marker = pos.immutable();
        player.sendSystemMessage(Component.literal("Room marker selected at " + pos.toShortString()));
    }

    public static void configureController(ServerPlayer player, String id, RoomType type) {
        Session session = session(player);
        if (session.controller == null) throw new IllegalStateException("select a room controller first");
        session.controllerId = id;
        session.controllerType = type;
        player.sendSystemMessage(Component.literal("Room controller configured as " + id + " (" + type.id() + ")."));
    }

    public static void configureMarker(ServerPlayer player, RoomMarkerType type, String dataId, String connectionId) {
        Session session = session(player);
        Selection selection = selection(player);
        if (session.marker == null) throw new IllegalStateException("select a marker block first");
        if (selection == null) throw new IllegalStateException("select two room corners first");
        BlockPos min = selection.min();
        BlockPos marker = session.marker;
        session.markers.add(new RoomMarker(type, marker.getX() - min.getX(), marker.getY() - min.getY(), marker.getZ() - min.getZ(),
                "north", dataId, connectionId, 1, 1));
        player.sendSystemMessage(Component.literal("Configured " + type.name().toLowerCase() + " marker."));
    }

    public static List<RoomMarker> markers(ServerPlayer player) {
        return List.copyOf(session(player).markers);
    }

    private static Session session(ServerPlayer player) {
        return SESSIONS.computeIfAbsent(player.getUUID(), ignored -> new Session());
    }

    private static void sync(ServerPlayer player, boolean clear) {
        Session session = session(player);
        PacketDistributor.sendToPlayer(player, new com.revilodev.avarice.network.RoomSelectionPayload(
                session.first == null ? BlockPos.ZERO : session.first,
                session.second == null ? BlockPos.ZERO : session.second,
                clear));
    }

    private static final class Session {
        private BlockPos first;
        private BlockPos second;
        private BlockPos controller;
        private BlockPos marker;
        private String controllerId;
        private RoomType controllerType;
        private final List<RoomMarker> markers = new ArrayList<>();
    }
}
