package com.revilodev.avarice.room;

import com.revilodev.avarice.registry.AvariceBlocks;
import com.revilodev.avarice.world.block.RoomEditData;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.server.level.ServerLevel;

public final class RoomCapture implements RoomTasks.Step {
    private static final long MAX_VOLUME = Long.getLong("avarice.captureVolume", 32_000_000L);
    private final ServerLevel level;
    private final Selection selection;
    private final RoomEditData.Controller settings;
    private final long volume;
    private final LinkedHashMap<String, Integer> palette = new LinkedHashMap<>();
    private final java.util.Map<net.minecraft.world.level.block.state.BlockState, Integer> states = new java.util.IdentityHashMap<>();
    private final List<RoomBlock> blocks = new ArrayList<>();
    private final List<RoomMarker> markers = new ArrayList<>();
    private long processed;

    public RoomCapture(ServerLevel level, Selection selection, RoomEditData.Controller settings) {
        this.level = level;
        this.selection = selection;
        this.settings = settings;
        this.volume = selection.volume();
        if (volume > MAX_VOLUME) throw new IllegalArgumentException("Selection exceeds the server capture volume of " + MAX_VOLUME);
        if (!level.isInWorldBounds(selection.min()) || !level.isInWorldBounds(selection.max())
                || !level.getWorldBorder().isWithinBounds(selection.min()) || !level.getWorldBorder().isWithinBounds(selection.max())) {
            throw new IllegalArgumentException("Selection exceeds world bounds");
        }
        palette.put("minecraft:air", 0);
    }

    public long processed() { return processed; }

    @Override
    public boolean advance() {
        if (processed == volume) return true;
        var pos = selection.at(processed++);
        if (!level.hasChunkAt(pos)) level.getChunkAt(pos);
        var state = level.getBlockState(pos);
        if (state.isAir() || state.is(AvariceBlocks.ROOM_CONTROLLER.get()) || state.is(AvariceBlocks.MINI_CONTROLLER.get())) return processed == volume;
        var relative = pos.subtract(selection.min());
        if (state.is(AvariceBlocks.ROOM_MARKER.get())) {
            if (!(level.getBlockEntity(pos) instanceof RoomEditData data) || data.marker() == null) {
                throw new IllegalArgumentException("Configure the marker at " + pos.toShortString());
            }
            var marker = data.marker();
            markers.add(new RoomMarker(marker.type(), relative.getX(), relative.getY(), relative.getZ(), marker.facing(),
                    marker.dataId(), marker.connectionId(), marker.openingWidth(), marker.openingHeight(), marker.radius(),
                    marker.lootWeight(), marker.lootType(), marker.spawnPercent(), marker.locked()));
        } else {
            if (blocks.size() == RoomStore.MAX_BLOCKS) throw new IllegalArgumentException("Structure block budget exceeded");
            var entity = level.getBlockEntity(pos);
            int index = states.computeIfAbsent(state, key -> palette.computeIfAbsent(BlockStateParser.serialize(key), ignored -> palette.size()));
            blocks.add(new RoomBlock(relative.getX(), relative.getY(), relative.getZ(), index,
                    entity == null ? "" : entity.saveWithoutMetadata(level.registryAccess()).toString()));
        }
        return processed == volume;
    }

    public RoomSnapshot snapshot() {
        if (processed != volume) throw new IllegalStateException("Structure capture is incomplete");
        var def = new RoomDefinition(RoomDefinition.FORMAT_VERSION, RoomDefinition.id(settings.theme(), settings.name(), settings.variant()),
                settings.type(), selection.width(), selection.height(), selection.depth(), settings.originX(), settings.originY(), settings.originZ(),
                List.copyOf(palette.keySet()), List.copyOf(markers), settings.rotations(), settings.tags(), settings.weight(),
                settings.theme(), settings.name(), settings.variant());
        return new RoomSnapshot(def, List.copyOf(blocks));
    }
}
