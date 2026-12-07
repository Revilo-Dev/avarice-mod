package com.revilodev.avarice.room;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.LongConsumer;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import com.revilodev.avarice.registry.AvariceBlocks;

public final class RoomCapture {
    private RoomCapture() { }

    public static RoomSnapshot capture(ServerLevel level, Selection selection, String id, RoomType type) {
        return capture(level, selection, id, type, () -> false, ignored -> { });
    }

    public static RoomSnapshot capture(ServerLevel level, Selection selection, String id, RoomType type, List<RoomMarker> markers) {
        return capture(level, selection, id, type, markers, () -> false, ignored -> { });
    }

    public static RoomSnapshot capture(ServerLevel level, Selection selection, String id, RoomType type,
                                       BooleanSupplier cancelled, LongConsumer progress) {
        return capture(level, selection, id, type, List.of(), cancelled, progress);
    }

    public static RoomSnapshot capture(ServerLevel level, Selection selection, String id, RoomType type, List<RoomMarker> markers,
                                       BooleanSupplier cancelled, LongConsumer progress) {
        BlockPos min = selection.min();
        Map<String, Integer> palette = new LinkedHashMap<>();
        List<RoomBlock> blocks = new ArrayList<>();
        long processed = 0;
        for (long y = 0; y < selection.heightLong(); y++) {
            for (long z = 0; z < selection.depthLong(); z++) {
                for (long x = 0; x < selection.widthLong(); x++) {
                    if (cancelled.getAsBoolean()) throw new IllegalStateException("room capture cancelled after " + processed + " blocks");
                    BlockPos pos = min.offset(Math.toIntExact(x), Math.toIntExact(y), Math.toIntExact(z));
                    if (!level.hasChunkAt(pos)) throw new IllegalStateException("selection contains an unloaded chunk at " + pos.toShortString());
                    var state = level.getBlockState(pos);
                    String stateId = state.is(AvariceBlocks.ROOM_CONTROLLER.get()) || state.is(AvariceBlocks.ROOM_MARKER.get())
                            ? "minecraft:air" : BlockStateParser.serialize(state);
                    int paletteIndex = palette.computeIfAbsent(stateId, ignored -> palette.size());
                    String blockEntity = "";
                    var entity = level.getBlockEntity(pos);
                    if (entity != null && entity.getType() != null) blockEntity = entity.saveWithoutMetadata(level.registryAccess()).toString();
                    blocks.add(new RoomBlock(Math.toIntExact(x), Math.toIntExact(y), Math.toIntExact(z), paletteIndex, blockEntity));
                    progress.accept(++processed);
                }
            }
        }
        RoomDefinition definition = new RoomDefinition(RoomDefinition.FORMAT_VERSION, id, type, selection.width(), selection.height(), selection.depth(), 0, 0, 0,
                List.copyOf(palette.keySet()), List.copyOf(markers), List.of(RoomRotation.NONE), List.of(), 1);
        return new RoomSnapshot(definition, blocks);
    }
}
