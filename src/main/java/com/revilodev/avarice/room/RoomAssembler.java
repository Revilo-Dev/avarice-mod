package com.revilodev.avarice.room;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class RoomAssembler {
    private RoomAssembler() { }

    public static List<RoomPlacement> planFloor(List<RoomSnapshot> rooms, BlockPos origin) {
        return planFloor(rooms, origin, 0L);
    }

    public static List<RoomPlacement> planFloor(List<RoomSnapshot> rooms, BlockPos origin, long seed) {
        List<RoomPlacement> placements = new ArrayList<>();
        Random random = new Random(seed);
        int x = origin.getX();
        for (RoomType type : RoomType.values()) {
            List<RoomSnapshot> candidates = rooms.stream().filter(value -> value.definition().type() == type).toList();
            if (candidates.isEmpty()) throw new IllegalArgumentException("missing room type " + type.id());
            RoomSnapshot room = candidates.get(random.nextInt(candidates.size()));
            RoomPlacement placement = new RoomPlacement(room, new BlockPos(x, origin.getY(), origin.getZ()), RoomRotation.NONE);
            if (placements.stream().anyMatch(existing -> overlaps(existing, placement))) throw new IllegalStateException("room bounds overlap");
            placements.add(placement);
            x += placement.width();
        }
        return List.copyOf(placements);
    }

    public static int placeFloor(ServerLevel level, List<RoomPlacement> placements) {
        validateConnections(placements);
        int placed = 0;
        for (RoomPlacement placement : placements) {
            RoomDefinition definition = placement.room().definition();
            for (RoomBlock block : placement.room().blocks()) {
                int x = placement.rotation().x(block.x(), block.z(), definition.width(), definition.depth());
                int z = placement.rotation().z(block.x(), block.z(), definition.width(), definition.depth());
                String stateId = definition.palette().get(block.paletteIndex());
                var parsed = parseState(level, stateId);
                if (parsed.isAir()) continue;
                level.setBlock(new BlockPos(placement.origin().getX() + x, placement.origin().getY() + block.y(), placement.origin().getZ() + z), parsed, Block.UPDATE_ALL);
                placed++;
            }
            processMarkers(level, placement);
        }
        return placed;
    }

    public static boolean overlaps(RoomPlacement first, RoomPlacement second) {
        return first.origin().getX() < second.origin().getX() + second.width()
                && first.origin().getX() + first.width() > second.origin().getX()
                && first.origin().getY() < second.origin().getY() + second.room().definition().height()
                && first.origin().getY() + first.room().definition().height() > second.origin().getY()
                && first.origin().getZ() < second.origin().getZ() + second.depth()
                && first.origin().getZ() + first.depth() > second.origin().getZ();
    }

    private static void validateConnections(List<RoomPlacement> placements) {
        for (int index = 1; index < placements.size(); index++) {
            RoomPlacement previous = placements.get(index - 1);
            RoomPlacement current = placements.get(index);
            RoomMarker outgoing = connection(previous, "east");
            RoomMarker incoming = connection(current, "west");
            if (outgoing == null) throw new IllegalStateException("previous room has no east floor_one connection");
            if (incoming == null) throw new IllegalStateException("next room has no west floor_one connection");
            if (outgoing.connectionId().isBlank() || !outgoing.connectionId().equals(incoming.connectionId())) throw new IllegalStateException("room connection identifiers do not match");
            if (outgoing.openingWidth() != incoming.openingWidth() || outgoing.openingHeight() != incoming.openingHeight()) throw new IllegalStateException("room connection openings do not match");
            BlockPos outgoingPos = markerPos(previous, outgoing);
            BlockPos incomingPos = markerPos(current, incoming);
            if (outgoingPos.getX() + 1 != incomingPos.getX()
                    || outgoingPos.getZ() != incomingPos.getZ()
                    || outgoingPos.getY() != incomingPos.getY()) throw new IllegalStateException("room connections are not aligned");
        }
    }

    private static RoomMarker connection(RoomPlacement placement, String facing) {
        return placement.room().definition().markers().stream()
                .filter(marker -> marker.type() == RoomMarkerType.CONNECTION
                        && placement.rotation().facing(marker.facing()).equals(facing))
                .findFirst().orElse(null);
    }

    private static BlockPos markerPos(RoomPlacement placement, RoomMarker marker) {
        int x = placement.rotation().x(marker.x(), marker.z(), placement.room().definition().width(), placement.room().definition().depth());
        int z = placement.rotation().z(marker.x(), marker.z(), placement.room().definition().width(), placement.room().definition().depth());
        return new BlockPos(placement.origin().getX() + x, placement.origin().getY() + marker.y(), placement.origin().getZ() + z);
    }

    private static void processMarkers(ServerLevel level, RoomPlacement placement) {
        for (RoomMarker marker : placement.room().definition().markers()) {
            int x = placement.rotation().x(marker.x(), marker.z(), placement.room().definition().width(), placement.room().definition().depth());
            int z = placement.rotation().z(marker.x(), marker.z(), placement.room().definition().width(), placement.room().definition().depth());
            BlockPos pos = new BlockPos(placement.origin().getX() + x, placement.origin().getY() + marker.y(), placement.origin().getZ() + z);
            if (marker.type() == RoomMarkerType.POINT_OF_INTEREST) {
                var block = BuiltInRegistries.BLOCK.get(Identifier.parse(marker.dataId())).map(holder -> holder.value()).orElse(null);
                if (block == null) throw new IllegalArgumentException("missing point of interest block " + marker.dataId());
                level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
            } else if (marker.type() == RoomMarkerType.MOB_SPAWN) {
                var type = BuiltInRegistries.ENTITY_TYPE.get(Identifier.parse(marker.dataId())).map(holder -> holder.value()).orElse(null);
                if (type == null) throw new IllegalArgumentException("missing mob spawn entity " + marker.dataId());
                EntityType<?> entityType = type;
                var entity = entityType.create(level, EntitySpawnReason.COMMAND);
                if (entity == null) throw new IllegalArgumentException("could not create mob " + marker.dataId());
                entity.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                level.addFreshEntity(entity);
            } else if (marker.type() == RoomMarkerType.CHEST_SPAWN || marker.type() == RoomMarkerType.SUBSTRUCTURE_SPAWN) {
                throw new IllegalStateException(marker.type().name().toLowerCase(java.util.Locale.ROOT) + " markers are validated but not placed by the proof generator");
            }
        }
    }

    private static net.minecraft.world.level.block.state.BlockState parseState(ServerLevel level, String stateId) {
        try {
            return BlockStateParser.parseForBlock(level.registryAccess().lookupOrThrow(Registries.BLOCK), stateId, false).blockState();
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException exception) {
            throw new IllegalArgumentException("invalid room block state " + stateId, exception);
        }
    }
}
