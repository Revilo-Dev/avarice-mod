package com.revilodev.avarice.room;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class EntryStructureTest {
    @Test void capturedDoorwayShipsWithItsBuiltInPortal() throws Exception {
        try (var stream = getClass().getResourceAsStream("/data/avarice/structures/special/abyss-doorway-01.json")) {
            assertNotNull(stream);
            var room = RoomStore.readJson(new InputStreamReader(stream, StandardCharsets.UTF_8));
            assertEquals("abyss-doorway-01", room.definition().id());
            assertEquals(RoomType.SPECIAL_ROOM, room.definition().type());
            assertEquals(775, room.blocks().size());
            assertTrue(room.hasBlock("avarice:dungeon_gateway"));
            var placement = com.revilodev.avarice.world.AbyssManager.entry(room);
            assertEquals(0, placement.origin().getY(), "doorway foundation must sit at abyss floor height");
            assertFalse(placement.contains(new net.minecraft.core.BlockPos(0, 1, 6)), "entry build must leave the arrival point clear");
            assertTrue(room.blocks().stream().anyMatch(block -> room.definition().palette().get(block.paletteIndex()).startsWith("avarice:dungeon_gateway")
                    && placement.at(block.x(), block.y(), block.z()).equals(new net.minecraft.core.BlockPos(0, 1, 0))));
        }
    }
}
