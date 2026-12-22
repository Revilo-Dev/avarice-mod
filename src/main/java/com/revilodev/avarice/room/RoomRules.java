package com.revilodev.avarice.room;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;

public record RoomRules(String theme, List<RoomType> sequence, int attempts, int startingRooms, double growth,
                        int minimumExitDistance, int treasureRooms) {
    public RoomRules(String theme, List<RoomType> sequence, int attempts) {
        this(theme, sequence, attempts, sequence.size(), 1.0D, 1, 1);
    }

    public RoomRules {
        sequence = List.copyOf(sequence);
        if (theme.isBlank() || sequence.size() < 2 || sequence.size() > 64 || sequence.getFirst() != RoomType.ENTRY_ROOM
                || sequence.getLast() != RoomType.EXIT_ROOM || attempts < 1 || attempts > 100_000
                || startingRooms < 2 || growth < 1.0D || !Double.isFinite(growth)
                || minimumExitDistance < 1 || treasureRooms < 0) {
            throw new IllegalArgumentException("Invalid tower generation rules");
        }
    }

    public static RoomRules load(MinecraftServer server) throws IOException {
        var id = Identifier.fromNamespaceAndPath("avarice", "dungeon_rules/default.json");
        try (var reader = server.getResourceManager().openAsReader(id)) {
            var json = JsonParser.parseReader(reader).getAsJsonObject();
            var sequence = new ArrayList<RoomType>();
            json.getAsJsonArray("sequence").forEach(type -> sequence.add(RoomType.parse(type.getAsString())));
            return new RoomRules(json.get("theme").getAsString(), sequence, json.get("attempts").getAsInt(),
                    json.get("starting_rooms").getAsInt(), json.get("growth").getAsDouble(),
                    json.get("minimum_exit_distance").getAsInt(), json.get("treasure_rooms").getAsInt());
        }
    }

    public int roomCount(int floor) {
        if (floor < 1) throw new IllegalArgumentException("floor must be positive");
        return Math.max(startingRooms, Math.toIntExact(Math.round(startingRooms * Math.pow(growth, floor - 1))));
    }

    public int floorRadius(int floor) {
        return Math.toIntExact(Math.round(160.0D * Math.pow(growth, floor - 1)));
    }

    public RoomRules withTreasures(int floor, int bonus) {
        if (bonus < -512 || bonus > 512) throw new IllegalArgumentException("invalid treasure room bonus");
        int adjusted = Math.max(0, Math.addExact(treasureRooms, bonus));
        int change = adjusted - treasureRooms;
        return new RoomRules(theme, sequence, attempts, Math.max(3, Math.addExact(roomCount(floor), change)), 1,
                minimumExitDistance, adjusted);
    }

    public String connectionId(int floor) {
        if (floor < 1) throw new IllegalArgumentException("floor must be positive");
        String connectionTheme = theme.equals("archive") ? "forgotten_archives" : theme;
        return connectionTheme + "_" + ((floor - 1) / 10 + 1);
    }
}
