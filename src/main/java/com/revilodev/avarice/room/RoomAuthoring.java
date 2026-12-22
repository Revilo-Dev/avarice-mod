package com.revilodev.avarice.room;

import com.revilodev.avarice.devtools.DevEnv;
import com.revilodev.avarice.world.StructureWorld;
import com.revilodev.avarice.world.block.RoomEditData;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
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
    private static final int ALL_RANGE = 4096;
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
        message(player, editing ? "Edit mode enabled. Left click and right click the corners with a copper axe."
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

    public static void delete(ServerPlayer player, RoomEditData editor) throws IOException {
        if (!enabled(player) || !editor.isController() || editor.getLevel() != player.level()
                || !player.blockPosition().closerThan(editor.getBlockPos(), 8)) throw new IllegalArgumentException("Structure controller is not accessible.");
        var server = player.level().getServer();
        if (RoomTasks.busy(server)) throw new IllegalStateException("Wait for the current structure jobs to finish before deleting.");
        var level = (ServerLevel) player.level();
        var bounds = editor.selection();
        if (bounds == null) throw new IllegalArgumentException("Set both structure corners before deleting.");
        checkBounds(level, bounds);
        long volume = bounds.volume();
        if (volume > Long.getLong("avarice.captureVolume", 32_000_000L)) throw new IllegalArgumentException("Structure exceeds the server deletion volume.");
        var settings = editor.controller();
        String id = RoomDefinition.id(settings.theme(), settings.name(), settings.variant());
        var controller = editor.getBlockPos().immutable();
        RoomLibrary.delete(server, settings.type(), id);
        editMode(player, editor, false);
        StructureWorld.deleted(level, controller);
        var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        message(player, "Deleting " + settings.type().id() + "/" + id + " (" + volume + " positions)");
        RoomTasks.enqueue(server, player.getUUID(), new RoomTasks.Step() {
            private long cursor;
            @Override public boolean advance() {
                var pos = bounds.at(cursor++);
                if (!level.hasChunkAt(pos)) level.getChunkAt(pos);
                level.setBlock(pos, air, net.minecraft.world.level.block.Block.UPDATE_ALL | net.minecraft.world.level.block.Block.UPDATE_SUPPRESS_DROPS);
                return cursor == volume;
            }
        }, () -> {
            level.setBlock(controller, air, net.minecraft.world.level.block.Block.UPDATE_ALL | net.minecraft.world.level.block.Block.UPDATE_SUPPRESS_DROPS);
            message(player, "Deleted " + settings.type().id() + "/" + id + ", its placed blocks and controller.");
        }, failure -> message(player, "Deletion interrupted: " + failure + ". Blocks already cleared remain deleted."));
    }

    public static void clearCorners(ServerPlayer player) {
        var editor = target(player, player.blockPosition());
        if (editor == null) {
            message(player, "No tower structure is in edit mode.");
            return;
        }
        editor.setController(editor.controller(), null);
        message(player, "Structure corners cleared.");
    }

    public static void report(ServerPlayer player) {
        var editor = target(player, player.blockPosition());
        var bounds = editor == null ? null : editor.selection();
        message(player, bounds == null ? "No complete bounds on a nearby tower structure in edit mode." : description(bounds));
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
        save(player, editor, settings, bounds, validate, saveAs, () -> { }, error -> message(player, "Save failed: " + error));
    }

    public static void saveAll(ServerPlayer player) {
        var editors = RoomEditData.nearby(player.level(), player.blockPosition(), ALL_RANGE).stream()
                .filter(RoomEditData::isController).filter(editor -> editor.selection() != null).toList();
        if (editors.isEmpty()) {
            message(player, "No structure bounds found in loaded edit areas.");
            return;
        }
        message(player, "Saving " + editors.size() + " structures...");
        saveNext(player, editors, 0);
    }

    private static void saveNext(ServerPlayer player, List<RoomEditData> editors, int index) {
        if (index == editors.size()) {
            message(player, "Saved all structures.");
            return;
        }
        var editor = editors.get(index);
        try {
            save(player, editor, editor.controller(), editor.selection(), false, false,
                    () -> saveNext(player, editors, index + 1), error -> {
                        message(player, "Save failed for " + editor.label() + ": " + error);
                        saveNext(player, editors, index + 1);
                    });
        } catch (RuntimeException exception) {
            message(player, "Save failed for " + editor.label() + ": " + exception.getMessage());
            saveNext(player, editors, index + 1);
        }
    }

    private static void save(ServerPlayer player, RoomEditData editor, RoomEditData.Controller settings,
                             Selection bounds, boolean validate, boolean saveAs, Runnable complete,
                             java.util.function.Consumer<String> failed) {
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
            boolean captured = capture.advance();
            if (capture.processed() % 100_000 == 0) message(player, "Captured " + capture.processed() + " / " + volume);
            return captured;
        }, () -> {
            try {
                var room = capture.snapshot();
                if (validate) {
                    RoomLibrary.check(server, room);
                    message(player, "Valid structure " + RoomLibrary.key(room));
                    complete.run();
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
                        complete.run();
                    }, failed);
                }
            } catch (IOException e) {
                throw new IllegalStateException(e.getMessage(), e);
            }
        }, failure -> failed.accept("Structure capture failed: " + failure));
    }

    public static void resetAll(ServerPlayer player) {
        var editors = RoomEditData.nearby(player.level(), player.blockPosition(), ALL_RANGE).stream()
                .filter(RoomEditData::isController).filter(editor -> editor.selection() != null).toList();
        if (editors.isEmpty()) {
            message(player, "No structure bounds found in loaded edit areas.");
            return;
        }
        message(player, "Resetting " + editors.size() + " structures...");
        resetNext(player, editors, 0);
    }

    private static void resetNext(ServerPlayer player, List<RoomEditData> editors, int index) {
        if (index == editors.size()) {
            message(player, "Reset all structures to their saved versions.");
            return;
        }
        var editor = editors.get(index);
        var bounds = editor.selection();
        try {
            var settings = editor.controller();
            var id = RoomDefinition.id(settings.theme(), settings.name(), settings.variant());
            var room = RoomLibrary.get(player.level().getServer(), settings.type(), id);
            RoomTasks.enqueue(player.level().getServer(), player.getUUID(), new RoomTasks.Step() {
                private long cursor;

                @Override public boolean advance() {
                    var pos = bounds.at(cursor++);
                    if (!player.level().getBlockState(pos).isAir()) {
                        player.level().setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),
                                net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_SUPPRESS_DROPS);
                    }
                    return cursor == bounds.volume();
                }
            }, () -> {
                try {
                    StructureWorld.placeForEditing(player, (ServerLevel) player.level(),
                            new RoomPlacement(room, bounds.min(), RoomRotation.NONE), editor,
                            () -> resetNext(player, editors, index + 1),
                            error -> {
                                message(player, "Reset failed for " + editor.label() + ": " + error);
                                resetNext(player, editors, index + 1);
                            });
                } catch (RuntimeException exception) {
                    message(player, "Reset failed for " + editor.label() + ": " + exception.getMessage());
                    resetNext(player, editors, index + 1);
                }
            }, error -> {
                message(player, "Reset failed for " + editor.label() + ": " + error);
                resetNext(player, editors, index + 1);
            });
        } catch (Exception exception) {
            message(player, "Reset failed for " + editor.label() + ": " + exception.getMessage());
            resetNext(player, editors, index + 1);
        }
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
