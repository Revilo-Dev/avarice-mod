package com.revilodev.avarice.room;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public final class RoomFixtures {
    private static final Gson GSON = new Gson();
    private static final String[] IDS = {"hallway", "corridor", "room", "special_room", "boss_room", "spawn_room", "treasure_room"};

    private RoomFixtures() { }

    public static List<RoomSnapshot> load() throws IOException {
        List<RoomSnapshot> rooms = new ArrayList<>();
        for (String id : IDS) {
            String path = "/data/avarice/rooms/" + id + ".json";
            var stream = RoomFixtures.class.getResourceAsStream(path);
            if (stream == null) throw new IOException("missing fixture room " + path);
            try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                RoomDefinition definition = GSON.fromJson(reader, RoomDefinition.class);
                List<RoomBlock> blocks = new ArrayList<>();
                for (int z = 0; z < definition.depth(); z++) {
                    for (int x = 0; x < definition.width(); x++) blocks.add(new RoomBlock(x, 0, z, 0, ""));
                }
                rooms.add(new RoomSnapshot(definition, blocks));
            }
        }
        return List.copyOf(rooms);
    }
}
