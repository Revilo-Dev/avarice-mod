package com.revilodev.avarice.room;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class RoomFrameworkTest {
    @Test
    void selectionUsesInclusiveOverflowSafeDimensions() {
        Selection selection = new Selection(new BlockPos(4, -2, 9), new BlockPos(1, 1, 5));
        assertEquals(4, selection.width());
        assertEquals(4, selection.height());
        assertEquals(5, selection.depth());
        assertEquals(80, selection.volume());
    }

    @Test
    void selectionVolumeRejectsOverflow() {
        Selection selection = new Selection(new BlockPos(Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE),
                new BlockPos(Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE));
        assertThrows(ArithmeticException.class, selection::volume);
    }

    @Test
    void rotationsTransformCoordinatesAndDimensions() {
        assertEquals(3, RoomRotation.CLOCKWISE_90.width(2, 3));
        assertEquals(2, RoomRotation.CLOCKWISE_90.depth(2, 3));
        assertEquals(2, RoomRotation.CLOCKWISE_90.x(0, 0, 2, 3));
        assertEquals(0, RoomRotation.CLOCKWISE_90.z(0, 0, 2, 3));
        assertEquals("south", RoomRotation.CLOCKWISE_90.facing("east"));
    }

    @Test
    void overlapDetectionRejectsIntersectingBounds() {
        RoomSnapshot first = snapshot("first", RoomType.ROOM);
        RoomSnapshot second = snapshot("second", RoomType.CORRIDOR);
        assertTrue(RoomAssembler.overlaps(new RoomPlacement(first, BlockPos.ZERO, RoomRotation.NONE),
                new RoomPlacement(second, new BlockPos(1, 0, 0), RoomRotation.NONE)));
        assertFalse(RoomAssembler.overlaps(new RoomPlacement(first, BlockPos.ZERO, RoomRotation.NONE),
                new RoomPlacement(second, new BlockPos(9, 0, 0), RoomRotation.NONE)));
    }

    @Test
    void roomPayloadRoundTripsAndFailedValidationDoesNotReplaceRoom() throws Exception {
        var root = Files.createTempDirectory("avarice-rooms");
        var store = new RoomStore(root);
        RoomSnapshot valid = snapshot("test", RoomType.ROOM);
        store.save(valid);
        assertEquals(valid.definition().id(), store.load("test").definition().id());
        RoomSnapshot invalid = new RoomSnapshot(valid.definition(), List.of(new RoomBlock(8, 0, 0, 0, "")));
        assertThrows(IllegalArgumentException.class, () -> store.save(invalid));
        assertEquals(1, store.load("test").blocks().size());
    }

    @Test
    void malformedRoomVersionIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new RoomDefinition(2, "test", RoomType.ROOM, 1, 1, 1, 0, 0, 0,
                List.of("minecraft:stone"), List.of(), List.of(RoomRotation.NONE), List.of(), 1));
    }

    private static RoomSnapshot snapshot(String id, RoomType type) {
        RoomDefinition definition = new RoomDefinition(1, id, type, 2, 1, 1, 0, 0, 0,
                List.of("minecraft:stone"), List.of(), List.of(RoomRotation.NONE), List.of(), 1);
        return new RoomSnapshot(definition, List.of(new RoomBlock(0, 0, 0, 0, "")));
    }
}
