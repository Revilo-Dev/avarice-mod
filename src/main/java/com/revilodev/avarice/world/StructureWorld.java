package com.revilodev.avarice.world;

import com.google.gson.Gson;
import java.util.Arrays;
import com.mojang.serialization.Codec;
import com.revilodev.avarice.Avarice;
import com.revilodev.avarice.dungeon.DungeonLocation;
import com.revilodev.avarice.registry.AvariceBlocks;
import com.revilodev.avarice.room.RoomAssembler;
import com.revilodev.avarice.room.RoomAuthoring;
import com.revilodev.avarice.room.RoomLibrary;
import com.revilodev.avarice.room.RoomPlacement;
import com.revilodev.avarice.room.RoomRotation;
import com.revilodev.avarice.room.RoomSnapshot;
import com.revilodev.avarice.room.RoomTasks;
import com.revilodev.avarice.room.Selection;
import com.revilodev.avarice.world.block.RoomEditData;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.LevelData;

public final class StructureWorld {
    private static final Identifier TYPE = Identifier.fromNamespaceAndPath(Avarice.MODID, "structure_world");
    private static final BlockPos SPAWN = new BlockPos(0, 4, 0);
    private static final int GUTTER = 10;
    private static final java.util.UUID GALLERY_JOB = new java.util.UUID(0, 1);

    private StructureWorld() { }

    public static boolean isGallery(net.minecraft.world.level.Level level) {
        return level.dimensionTypeRegistration().unwrapKey().map(key -> key.identifier().equals(TYPE)).orElse(false);
    }

    public static boolean returnToSpawn(ServerPlayer player, ServerLevel level) {
        return AvariceTeleporter.teleport(player, level, DungeonLocation.at(level.dimension(), SPAWN, 0));
    }

    public static void open(ServerLevel level) {
        var server = level.getServer();
        server.setDefaultGameType(GameType.CREATIVE);
        server.getGameRules().set(net.minecraft.world.level.gamerules.GameRules.SPAWN_MOBS, false, server);
        server.getGameRules().set(net.minecraft.world.level.gamerules.GameRules.RESPAWN_RADIUS, 0, server);
        server.setRespawnData(LevelData.RespawnData.of(level.dimension(), SPAWN, 0, 0));
        // patch the spawn only when an older gallery preset generated void terrain
        if (level.getBlockState(SPAWN.below()).isAir()) level.setBlock(SPAWN.below(), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        try {
            refresh(level, null, true);
            removeLegacyLabels(level);
        } catch (IOException | RuntimeException e) {
            Avarice.LOGGER.error("Could not open the structure gallery", e);
        }
    }

    public static void refresh(ServerLevel level, ServerPlayer player, boolean rebuild) throws IOException {
        if (!isGallery(level)) throw new IllegalArgumentException("Open Avarice Structure World first");
        var server = level.getServer();
        if (RoomTasks.busy(server, GALLERY_JOB)) throw new IllegalStateException("The gallery is already updating");
        RoomLibrary.refresh(server);
        var data = data(level);
        var catalogue = RoomLibrary.rooms(server);
        int nextRow = data.instances.stream().mapToInt(value -> value.z() + value.depth() + GUTTER).max().orElse(12);
        int x = 0;
        int z = nextRow;
        int depth = 0;
        String type = "";
        int retained = 0;
        BlockPos firstNew = null;
        var queue = new ArrayList<Runnable>();
        for (var room : catalogue) {
            var def = room.definition();
            var key = RoomLibrary.key(room);
            var previous = data.instances.reversed().stream().filter(instance -> instance.key().equals(key)).findFirst().orElse(null);
            if (previous != null && (!rebuild || previous.revision() == room.hashCode() && previous.complete())) {
                if (!previous.complete() || previous.revision() != room.hashCode()) retained++;
                continue;
            }
            if (previous != null) retained++;
            if (!type.equals(def.type().id()) || x > 144) {
                if (depth != 0) z = Math.addExact(z, depth + GUTTER);
                x = 0;
                depth = 0;
                type = def.type().id();
            }
            var origin = new BlockPos(x, SPAWN.getY(), z);
            if (firstNew == null) firstNew = origin;
            x = Math.addExact(x, def.width() + GUTTER);
            depth = Math.max(depth, def.depth());
            var placement = new RoomPlacement(room, origin, RoomRotation.NONE);
            RoomAssembler.checkBounds(level, placement);
            var controller = origin.offset(0, 0, -2);
            var instance = new Instance(key, room.hashCode(), origin.getX(), origin.getY(), origin.getZ(),
                    placement.width(), def.height(), placement.depth(), controller.getX(), controller.getY(), controller.getZ(), false);
            queue.add(() -> queuePlot(level, player, data, placement, controller, instance));
        }
        if (player != null) RoomAuthoring.message(player, "Gallery: " + queue.size() + " new structures, " + retained
                + " existing plots kept." + (firstNew == null ? " All structures are current." : " Latest copies start at " + firstNew.toShortString()));
        queue.forEach(Runnable::run);
    }

    private static void queuePlot(ServerLevel level, ServerPlayer player, GalleryData data, RoomPlacement placement,
                                  BlockPos controller, Instance instance) {
        var bounds = new Selection(placement.origin(), placement.end());
        var blocks = RoomAssembler.blocks(level, placement);
        // record the plot before writing so a restart cannot overwrite an interrupted edit
        data.instances.add(instance);
        data.setDirty();
        long volume = bounds.volume();
        long[] checked = {0};
        boolean[] vacant = {false};
        RoomTasks.enqueue(level.getServer(), GALLERY_JOB, () -> {
            if (checked[0] < volume) {
                if (!level.getBlockState(bounds.at(checked[0]++)).isAir()) throw new IllegalStateException("Plot is occupied");
                return false;
            }
            if (!vacant[0]) {
                if (!level.getBlockState(controller).isAir()) throw new IllegalStateException("Plot controller location is occupied");
                vacant[0] = true;
            }
            return blocks.advance();
        }, () -> {
            RoomAssembler.editorMarkers(level, placement);
            level.setBlock(controller, AvariceBlocks.ROOM_CONTROLLER.get().defaultBlockState(), Block.UPDATE_ALL);
            if (level.getBlockEntity(controller) instanceof RoomEditData editor) configure(editor, placement.room(), bounds);
            data.instances.set(data.instances.indexOf(instance), instance.finished());
            data.setDirty();
        }, error -> {
            Avarice.LOGGER.error("Gallery structure {}: {}", instance.key(), error);
            if (player != null) RoomAuthoring.message(player, instance.key() + ": " + error);
        });
    }

    public static void placeForEditing(ServerPlayer player, ServerLevel level, RoomPlacement placement, RoomEditData editor) {
        placeForEditing(player, level, placement, editor, () -> { }, error -> RoomAuthoring.message(player, "Load failed: " + error));
    }

    public static void placeForEditing(ServerPlayer player, ServerLevel level, RoomPlacement placement, RoomEditData editor,
                                       Runnable complete, java.util.function.Consumer<String> failed) {
        var server = level.getServer();
        if (RoomTasks.busy(server, player.getUUID())) throw new IllegalStateException("A structure job is already running for you");
        var bounds = new Selection(placement.origin(), placement.end());
        var blocks = RoomAssembler.blocks(level, placement);
        long[] probe = {0L};
        long volume = bounds.volume();
        RoomAuthoring.message(player, "Checking placement space for " + placement.room().definition().id());
        RoomTasks.enqueue(server, player.getUUID(), () -> {
            if (probe[0] < volume) {
                if (!level.getBlockState(bounds.at(probe[0]++)).isAir()) {
                    throw new IllegalArgumentException("Use an empty placement area. Existing blocks were kept.");
                }
                return false;
            }
            return blocks.advance();
        }, () -> {
            RoomAssembler.editorMarkers(level, placement);
            configure(editor, placement.room(), bounds);
            RoomAuthoring.message(player, "Loaded " + RoomLibrary.key(placement.room()) + " at " + placement.origin().toShortString());
            complete.run();
        }, failed);
    }

    public static void saved(ServerLevel level, BlockPos controller, RoomSnapshot room, Selection bounds) {
        if (!isGallery(level)) return;
        var data = data(level);
        var instance = data.instances.stream().filter(value -> value.controller().equals(controller)).findFirst().orElse(null);
        if (instance == null) return;
        var origin = bounds.min();
        data.instances.set(data.instances.indexOf(instance), new Instance(RoomLibrary.key(room), room.hashCode(),
                origin.getX(), origin.getY(), origin.getZ(), bounds.width(), bounds.height(), bounds.depth(),
                controller.getX(), controller.getY(), controller.getZ(), true));
        data.setDirty();
    }

    public static void deleted(ServerLevel level, BlockPos controller) {
        if (!isGallery(level)) return;
        var data = data(level);
        if (data.instances.removeIf(instance -> instance.controller().equals(controller))) data.setDirty();
    }

    private static void configure(RoomEditData editor, RoomSnapshot room, Selection bounds) {
        var d = room.definition();
        editor.setController(new RoomEditData.Controller(d.theme(), d.name(), d.variant(), d.type(), d.allowedRotations(),
                d.originX(), d.originY(), d.originZ(), d.tags(), d.selectionWeight()), bounds);
    }

    private static void removeLegacyLabels(ServerLevel level) {
        var plots = data(level).instances.stream().filter(Instance::complete).toList().iterator();
        if (!plots.hasNext()) return;
        RoomTasks.enqueue(level.getServer(), new java.util.UUID(0, 3), () -> {
            var pos = plots.next().controller();
            if (level.getBlockEntity(pos) instanceof RoomEditData editor
                    && level.getBlockState(pos.west()).is(Blocks.OAK_SIGN)
                    && level.getBlockEntity(pos.west()) instanceof SignBlockEntity sign) {
                var settings = editor.controller();
                var lines = sign.getText(SignTextSlot.FRONT).getMessages(false).stream().map(line -> line.getString()).toList();
                if (lines.equals(List.of(settings.type().id(), settings.theme(), settings.name(), settings.variant()))) {
                    level.setBlock(pos.west(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                }
            }
            return !plots.hasNext();
        }, () -> { }, error -> Avarice.LOGGER.warn("Could not remove old gallery labels: {}", error));
    }

    private static GalleryData data(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(GalleryData.TYPE);
    }

    private record Instance(String key, int revision, int x, int y, int z, int width, int height, int depth,
                            int controllerX, int controllerY, int controllerZ, boolean complete) {
        BlockPos start() { return new BlockPos(x, y, z); }
        BlockPos controller() { return new BlockPos(controllerX, controllerY, controllerZ); }
        Instance finished() { return new Instance(key, revision, x, y, z, width, height, depth, controllerX, controllerY, controllerZ, true); }
    }

    private static final class GalleryData extends SavedData {
        private static final Gson GSON = new Gson();
        private static final SavedDataType<GalleryData> TYPE = new SavedDataType<>(
                Identifier.fromNamespaceAndPath("avarice", "structure_gallery"), GalleryData::new,
                Codec.STRING.xmap(GalleryData::read, data -> GSON.toJson(data.instances)));

        private static GalleryData read(String text) {
            var data = new GalleryData();
            data.instances.addAll(Arrays.asList(GSON.fromJson(text, Instance[].class)));
            return data;
        }
        private final List<Instance> instances = new ArrayList<>();
    }
}
