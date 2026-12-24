package com.revilodev.avarice.dungeon;

import com.revilodev.avarice.room.*;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class BedrockTest {
    private RoomPlacement room(int x, String facing, int doorX) {
        var door = new RoomMarker(RoomMarkerType.CONNECTION, doorX, 1, 2, facing, "", "door", 3, 2);
        var definition = new RoomDefinition(1, "test", RoomType.ROOM, 3, 4, 5, 0, 0, 0,
                List.of("minecraft:air"), List.of(door), List.of(RoomRotation.NONE), List.of(), 1);
        return new RoomPlacement(new RoomSnapshot(definition, List.of()), new BlockPos(x, 64, 0), RoomRotation.NONE);
    }
    @Test void structuresStayHollowWhileTheEnvelopeSurroundsEveryFace() {
        var first = room(0, "east", 2); var second = room(8, "west", 0);
        var bedrock = new Bedrock(List.of(first, second), List.of());
        assertEquals(new BlockPos(-1, 63, -1), bedrock.bounds().min());
        assertEquals(new BlockPos(11, 68, 5), bedrock.bounds().max());
        assertTrue(bedrock.protectedSpace(new BlockPos(1, 65, 2)));
        assertTrue(bedrock.protectedSpace(first.end()));
        assertFalse(bedrock.protectedSpace(new BlockPos(5, 65, 2)));
        assertFalse(bedrock.protectedSpace(new BlockPos(0, 63, 0)));
    }
    @Test void doorwayWidthAndHeadroomStayOpenAcrossGaps() {
        var first = room(0, "east", 2); var second = room(8, "west", 0);
        var path = java.util.stream.IntStream.rangeClosed(2, 8).mapToObj(x -> new BlockPos(x, 65, 2)).toList();
        var bedrock = new Bedrock(List.of(first, second), List.of(new RoomLink(first, second, path)));
        assertTrue(bedrock.protectedSpace(new BlockPos(5, 65, 1)));
        assertTrue(bedrock.protectedSpace(new BlockPos(5, 66, 3)));
        assertFalse(bedrock.protectedSpace(new BlockPos(5, 64, 2)));
        assertFalse(bedrock.protectedSpace(new BlockPos(5, 65, 0)));
    }
    @Test void rotatedStructuresKeepTheirFullInterior() {
        var source = room(0, "east", 2);
        var rotated = new RoomPlacement(source.room(), source.origin(), RoomRotation.CLOCKWISE_90);
        var bedrock = new Bedrock(List.of(rotated), List.of());
        assertTrue(bedrock.protectedSpace(rotated.at(2, 3, 4)));
        assertEquals(new BlockPos(5, 68, 3), bedrock.bounds().max());
    }
}
