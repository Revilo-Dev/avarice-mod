package com.revilodev.avarice.room;

import java.nio.file.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

final class RoomDeletionTest {
    @TempDir Path root;
    private static RoomSnapshot room(String name) {
        var definition = new RoomDefinition(1, name, RoomType.ROOM, 1, 1, 1, 0, 0, 0,
                List.of("minecraft:stone"), List.of(), List.of(RoomRotation.NONE), List.of(), 1).named("test", name, "01");
        return new RoomSnapshot(definition, List.of(new RoomBlock(0, 0, 0, 0, "")));
    }
    @Test void deletionRemovesBothWritableFormatsAndKeepsOtherStructures() throws Exception {
        var store = new RoomStore(root);
        var selected = room("selected");
        var neighbor = room("neighbor");
        store.save(selected);
        store.save(neighbor);
        var id = selected.definition().id();
        var json = store.path(RoomType.ROOM, id).resolveSibling(id + ".json");
        Files.writeString(json, "{}");
        store.delete(RoomType.ROOM, id);
        assertFalse(Files.exists(store.path(RoomType.ROOM, id)));
        assertFalse(Files.exists(json));
        assertEquals(java.util.Set.of(RoomLibrary.key(selected)), new RoomStore(root).deleted());
        assertEquals(neighbor, store.load(neighbor.definition().id()));
    }
    @Test void bundledEntriesCanBeDeletedWithoutAWritableCopyAndStayDeletedUntilExplicitlySaved() throws Exception {
        var store = new RoomStore(root);
        var selected = room("bundled");
        var id = selected.definition().id();
        store.delete(RoomType.ROOM, id);
        store.delete(RoomType.ROOM, id);
        assertTrue(new RoomStore(root).deleted().contains(RoomLibrary.key(selected)));
        store.save(selected);
        assertTrue(new RoomStore(root).deleted().isEmpty());
        assertEquals(selected, store.load(id));
    }
    @Test void deletionRejectsPathsOutsideTheLibrary() throws Exception {
        var library = root.resolve("library");
        var unrelated = root.resolve("untouched.json");
        Files.writeString(unrelated, "keep");
        var store = new RoomStore(library);
        assertThrows(IllegalArgumentException.class, () -> store.delete(RoomType.ROOM, "../../untouched"));
        assertEquals("keep", Files.readString(unrelated));
        assertFalse(Files.exists(library));
    }
}
