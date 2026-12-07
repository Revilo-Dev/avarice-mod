package com.revilodev.avarice.room;

import com.revilodev.avarice.devtools.DevEnv;
import com.revilodev.avarice.world.StructureWorld;
import com.revilodev.avarice.world.block.RoomEditData;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.level.Level;

public final class RoomAuthoring {
    public static final int AXE_RANGE = 96;
    private static final Map<UUID, Target> TARGETS = new HashMap<>();

    private RoomAuthoring() { }

    public static boolean enabled(ServerPlayer player) {
        return DevEnv.enabled() && (player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)
                || StructureWorld.isGallery((ServerLevel) player.level()) && player.level().getServer().isSingleplayerOwner(player.nameAndId()));
    }

    public static boolean select(ServerPlayer player, BlockPos pos, boolean first) {
        if (!enabled(player) || !player.isWithinBlockInteractionRange(pos, 1.0D)) return false;
        var level = (ServerLevel) player.level();
        var editor = target(player, pos);
        if (editor == null) return false;
        var other = first ? editor.second() : editor.first();
        try {
            if (other != null) checkBounds(level, new Selection(pos, other));
            editor.setCorner(pos, first);
            TARGETS.put(player.getUUID(), new Target(level.dimension(), editor.getBlockPos()));
            var bounds = editor.selection();
            message(player, (first ? "First corner: " : "Second corner: ") + pos.toShortString()
                    + (bounds == null ? "" : " | " + description(bounds)));
        } catch (IllegalArgumentException | ArithmeticException e) {
            message(player, e.getMessage());
        }
        return true;
    }

    public static void editMode(ServerPlayer player, RoomEditData editor, boolean editing) {
        editor.setEditing(editing);
        if (editing) TARGETS.put(player.getUUID(), new Target(player.level().dimension(), editor.getBlockPos()));
        else TARGETS.remove(player.getUUID(), new Target(player.level().dimension(), editor.getBlockPos()));
        message(player, editing ? "Edit mode enabled. Left click and right click the corners with a wooden axe."
                : "Edit mode disabled. Use the corner coordinate fields.");
    }

    public static void applyCorners(ServerPlayer player, RoomEditData editor, RoomEditData.Controller settings, Selection bounds) {
        if (editor.editing()) throw new IllegalStateException("Turn edit mode off to apply coordinates.");
        if (bounds == null) throw new IllegalArgumentException("Enter both corners first.");
        checkBounds((ServerLevel) player.level(), bounds);
        editor.setController(settings, bounds);
        message(player, "Bounds updated. " + description(bounds));
    }

    public static void checkBounds(ServerLevel level, Selection bounds) {
        if (!level.isInWorldBounds(bounds.min()) || !level.isInWorldBounds(bounds.max())
                || !level.getWorldBorder().isWithinBounds(bounds.min()) || !level.getWorldBorder().isWithinBounds(bounds.max())) {
            throw new IllegalArgumentException("Structure corners exceed world bounds.");
        }
        bounds.volume();
    }

    public static void forget(ServerPlayer player) { TARGETS.remove(player.getUUID()); }

    public static void clearCorners(ServerPlayer player) {
        var editor = target(player, player.blockPosition());
        if (editor == null) {
            message(player, "No dungeon structure is in edit mode.");
            return;
        }
        editor.setController(editor.controller(), null);
        message(player, "Structure corners cleared.");
    }

    public static void report(ServerPlayer player) {
        var editor = target(player, player.blockPosition());
        var bounds = editor == null ? null : editor.selection();
        message(player, bounds == null ? "No complete bounds on a nearby dungeon structure in edit mode." : description(bounds));
    }

    private static RoomEditData target(ServerPlayer player, BlockPos pos) {
        var level = (ServerLevel) player.level();
        var nearest = RoomEditData.nearestEditing(level, pos, AXE_RANGE);
        if (nearest != null) return nearest;
        var previous = TARGETS.get(player.getUUID());
        if (previous == null || !previous.dimension().equals(level.dimension())) return null;
        return level.getBlockEntity(previous.pos()) instanceof RoomEditData editor && editor.isController() && editor.editing()
                ? editor : null;
    }

    public static String description(Selection selection) {
        return selection.min().toShortString() + " to " + selection.max().toShortString() + " | "
                + selection.widthLong() + " × " + selection.heightLong() + " × " + selection.depthLong() + " | " + selection.volume() + " blocks";
    }

    public static void save(ServerPlayer player, RoomEditData editor, RoomEditData.Controller settings,
                            Selection bounds, boolean validate, boolean saveAs) {
        var level = (ServerLevel) player.level();
        var server = level.getServer();
        if (RoomTasks.busy(server, player.getUUID())) throw new IllegalStateException("A structure job is already running for you");
        var capture = new RoomCapture(level, bounds, settings);
        var id = RoomDefinition.id(settings.theme(), settings.name(), settings.variant());
        var originalSettings = editor.controller();
        var originalFirst = editor.first();
        var originalSecond = editor.second();
        long volume = bounds.volume();
        message(player, "Capturing " + id + " (" + volume + " positions)");
        RoomTasks.enqueue(server, player.getUUID(), () -> {
            boolean complete = capture.advance();
            if (capture.processed() % 100_000 == 0) message(player, "Captured " + capture.processed() + " / " + volume);
            return complete;
        }, () -> {
            try {
                var room = capture.snapshot();
                if (validate) {
                    RoomLibrary.check(server, room);
                    message(player, "Valid structure " + RoomLibrary.key(room));
                } else {
                    if (saveAs && RoomLibrary.rooms(server).stream().anyMatch(old -> RoomLibrary.key(old).equals(RoomLibrary.key(room)))) {
                        throw new IOException("Save As requires an unused structure ID");
                    }
                    RoomLibrary.publish(server, room, () -> {
                        if (!editor.isRemoved() && originalSettings.equals(editor.controller())
                                && java.util.Objects.equals(originalFirst, editor.first())
                                && java.util.Objects.equals(originalSecond, editor.second())) {
                            editor.setController(settings, bounds);
                            StructureWorld.saved(level, editor.getBlockPos(), room, bounds);
                        }
                        message(player, "Saved " + RoomLibrary.key(room) + " with " + room.blocks().size() + " blocks");
                    }, error -> message(player, "Save failed: " + error));
                }
            } catch (IOException e) {
                throw new IllegalStateException(e.getMessage(), e);
            }
        }, failure -> message(player, "Structure capture failed: " + failure));
    }

    public static void load(ServerPlayer player, RoomEditData editor, RoomEditData.Controller settings, Selection selection) throws IOException {
        var level = (ServerLevel) player.level();
        var id = RoomDefinition.id(settings.theme(), settings.name(), settings.variant());
        var room = RoomLibrary.get(level.getServer(), settings.type(), id);
        var origin = selection == null ? editor.getBlockPos().offset(2, 0, 0) : selection.min();
        var placement = new RoomPlacement(room, origin, RoomRotation.NONE);
        if (placement.contains(editor.getBlockPos())) throw new IllegalArgumentException("Move the structure controller outside the placement bounds");
        StructureWorld.placeForEditing(player, level, placement, editor);
    }

    public static void message(ServerPlayer player, String text) {
        player.sendSystemMessage(Component.literal(text));
    }

    private record Target(ResourceKey<Level> dimension, BlockPos pos) { }
}
