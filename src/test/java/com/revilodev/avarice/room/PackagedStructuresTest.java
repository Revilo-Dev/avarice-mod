package com.revilodev.avarice.room;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.*;

final class PackagedStructuresTest {
    @Test void savedCapturesAreIncludedInTheDistributedResources() throws Exception {
        var root = Path.of(System.getProperty("avarice.projectDir"), "run/avarice/structures");
        assumeTrue(Files.isDirectory(root));
        var deleted = new RoomStore(root).deleted();
        try (var files = Files.walk(root)) {
            for (var file : files.filter(Files::isRegularFile).filter(path -> path.toString().endsWith(".room.gz")).toList()) {
                var saved = RoomStore.read(file);
                String key = RoomLibrary.key(saved);
                if (deleted.contains(key)) continue;
                try (var stream = getClass().getResourceAsStream("/data/avarice/structures/" + key + ".json")) {
                    assertNotNull(stream, "Missing packaged capture " + key + "; run exportStructures");
                    var packaged = RoomStore.readJson(new InputStreamReader(stream, StandardCharsets.UTF_8));
                    assertEquals(saved, packaged, "Stale packaged capture " + key + "; run exportStructures");
                }
            }
        }
        for (var key : deleted) assertNull(getClass().getResource("/data/avarice/structures/" + key + ".json"), "Deleted structure was packaged " + key);
    }
}
