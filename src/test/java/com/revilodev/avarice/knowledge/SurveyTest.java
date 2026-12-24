package com.revilodev.avarice.knowledge;

import static org.junit.jupiter.api.Assertions.*;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.*;
import org.junit.jupiter.api.Test;

final class SurveyTest {
    @Test void oldDiscoveriesRemainReadable() {
        var data = Survey.Discovery.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"floor\":\"run/1\",\"rooms\":[{\"x\":0,\"y\":0,\"z\":0,\"end_x\":9,\"end_y\":6,\"end_z\":9}]}" )).getOrThrow();
        assertEquals("common", data.rooms().getFirst().kind());
        assertTrue(data.links().isEmpty());
        assertTrue(data.peers().isEmpty());
    }
    @Test void markersAndPlayerColorsSurviveNetworkEncoding() {
        var data = new Survey.Discovery("run/1", List.of(new Survey.Room(0, 0, 0, 9, 6, 9, "treasure")),
                List.of(new Survey.Link(9, 4, 10, 4)), List.of(new Survey.Peer(UUID.randomUUID(), 5.25, 6.75, 90, Survey.peerColor(1))));
        assertEquals(data, Survey.Discovery.CODEC.parse(JsonOps.INSTANCE, Survey.Discovery.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow()).getOrThrow());
        var colors = new HashSet<Integer>();
        for (int index = 0; index < 32; index++) assertTrue(colors.add(Survey.peerColor(index)));
    }
    @Test void connectionsDoNotRevealUnknownRoomsOrAcceptDiagonalPaths() {
        var first = new Survey.Room(0, 0, 0, 9, 6, 9);
        var second = new Survey.Room(10, 0, 0, 19, 6, 9);
        var link = new Survey.Link(9, 4, 10, 4);
        var frontier = Survey.visibleLinks(List.of(link), List.of(first));
        assertEquals(1, frontier.size());
        assertFalse(frontier.getFirst().explored());
        assertEquals(link.width(), frontier.getFirst().width());
        assertTrue(Survey.visibleLinks(List.of(link), List.of()).isEmpty());
        assertEquals(List.of(link), Survey.visibleLinks(List.of(link), List.of(first, second)));
        assertFalse(first.containsXZ(10, 4));
        assertThrows(IllegalArgumentException.class, () -> new Survey.Link(0, 0, 1, 1));
    }
    @Test void doorwayWidthsAndUnexploredStateSurviveNetworkEncoding() {
        var link = new Survey.Link(9, 4, 10, 4, 5, false);
        assertEquals(link, Survey.Link.CODEC.parse(JsonOps.INSTANCE, Survey.Link.CODEC.encodeStart(JsonOps.INSTANCE, link).getOrThrow()).getOrThrow());
        var legacy = Survey.Link.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"x\":9,\"z\":4,\"end_x\":10,\"end_z\":4}")).getOrThrow();
        assertEquals(3, legacy.width());
        assertTrue(legacy.explored());
    }
}
