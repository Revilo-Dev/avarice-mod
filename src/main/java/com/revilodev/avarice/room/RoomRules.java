package com.revilodev.avarice.room;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;

public record RoomRules(String theme, List<RoomType> sequence, int attempts) {
    public RoomRules {
        sequence = List.copyOf(sequence);
        if (theme.isBlank() || sequence.size() < 2 || sequence.size() > 64 || sequence.getFirst() != RoomType.ENTRY_ROOM
                || sequence.getLast() != RoomType.EXIT_ROOM || attempts < 1 || attempts > 100_000) {
            throw new IllegalArgumentException("Dungeon rules need a theme, 2 to 64 pieces from entry to exit, and a bounded attempt budget");
        }
    }

    public static RoomRules load(MinecraftServer server) throws IOException {
        var id = Identifier.fromNamespaceAndPath("avarice", "dungeon_rules/default.json");
        try (var reader = server.getResourceManager().openAsReader(id)) {
            var json = JsonParser.parseReader(reader).getAsJsonObject();
            var sequence = new ArrayList<RoomType>();
            json.getAsJsonArray("sequence").forEach(type -> sequence.add(RoomType.parse(type.getAsString())));
            return new RoomRules(json.get("theme").getAsString(), sequence, json.get("attempts").getAsInt());
        }
    }
}
