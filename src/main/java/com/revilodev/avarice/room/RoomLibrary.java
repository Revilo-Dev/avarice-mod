package com.revilodev.avarice.room;

import com.revilodev.avarice.Avarice;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.WeakHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

public final class RoomLibrary {
    private static final Map<MinecraftServer, Map<String, RoomSnapshot>> CATALOGUES = new WeakHashMap<>();

    private static final java.util.Set<MinecraftServer> WRITING = java.util.Collections.newSetFromMap(new WeakHashMap<>());

    private RoomLibrary() { }

    public static Path root(MinecraftServer server) {
        return server.getServerDirectory().resolve("avarice/structures");
    }

    public static List<RoomSnapshot> rooms(MinecraftServer server) throws IOException {
        if (!CATALOGUES.containsKey(server)) refresh(server);
        return CATALOGUES.get(server).values().stream().sorted(Comparator
                .comparing((RoomSnapshot room) -> room.definition().type().id())
                .thenComparing(room -> room.definition().theme())
                .thenComparing(room -> room.definition().name())
                .thenComparing(room -> room.definition().variant()))
                .toList();
    }

    public static RoomSnapshot get(MinecraftServer server, RoomType type, String id) throws IOException {
        return rooms(server).stream().filter(room -> room.definition().type() == type && room.definition().id().equals(id))
                .findFirst().orElseThrow(() -> new IOException("Unknown structure " + type.id() + "/" + id));
    }

    public static void refresh(MinecraftServer server) throws IOException {
        requireIdle(server);
        var catalogue = new TreeMap<String, RoomSnapshot>();
        var deleted = new RoomStore(root(server)).deleted();
        var resources = server.getResourceManager().listResources("structures",
                id -> id.getNamespace().equals(Avarice.MODID) && id.getPath().endsWith(".json"));
        for (var entry : resources.entrySet()) {
            if (deleted.contains(entry.getKey().getPath().substring("structures/".length(), entry.getKey().getPath().length() - ".json".length()))) continue;
            try (var reader = entry.getValue().openAsReader()) {
                var room = RoomStore.readJson(reader);
                String key = key(room);
                if (!entry.getKey().getPath().equals("structures/" + key + ".json")) {
                    throw new IOException("Structure path must match " + key);
                }
                catalogue.put(key, room);
            } catch (RuntimeException | IOException exception) {
                throw new IOException(entry.getKey() + ": " + exception.getMessage(), exception);
            }
        }
        var writable = root(server);
        if (Files.isDirectory(writable)) {
            var local = new TreeMap<String, RoomSnapshot>();
            var captured = new TreeMap<String, RoomSnapshot>();
            try (var files = Files.walk(writable)) {
                for (var file : files.filter(Files::isRegularFile).sorted().toList()) {
                    String name = file.getFileName().toString();
                    if (!name.endsWith(".room.gz") && !name.endsWith(".json")) continue;
                    String relative = writable.relativize(file).toString().replace('\\', '/');
                    if (deleted.contains(relative.substring(0, relative.length() - (name.endsWith(".json") ? ".json".length() : ".room.gz".length())))) continue;
                    try {
                        RoomSnapshot room;
                        if (name.endsWith(".room.gz")) room = RoomStore.read(file);
                        else try (var reader = Files.newBufferedReader(file)) { room = RoomStore.readJson(reader); }
                        String key = key(room);
                        if (!writable.relativize(file).toString().replace('\\', '/').equals(key + (name.endsWith(".json") ? ".json" : ".room.gz"))) {
                            throw new IOException("Structure path must match " + key);
                        }
                        var source = name.endsWith(".room.gz") ? captured : local;
                        if (source.putIfAbsent(key, room) != null) throw new IOException("Duplicate writable structure " + key);
                    } catch (RuntimeException | IOException exception) {
                        throw new IOException(file + ": " + exception.getMessage(), exception);
                    }
                }
            }
            catalogue.putAll(local);
            catalogue.putAll(captured);
        }
        // publish only a fully validated catalogue
        RoomAssembler.validate(server.overworld(), catalogue.values());
        CATALOGUES.put(server, Map.copyOf(catalogue));
        Avarice.LOGGER.info("Loaded {} structures from packaged resources and server overrides at {}", catalogue.size(), writable.toAbsolutePath());
    }

    private static Map<String, RoomSnapshot> candidate(MinecraftServer server, RoomSnapshot room) throws IOException {
        rooms(server);
        var candidate = new TreeMap<>(CATALOGUES.get(server));
        String key = key(room);
        candidate.put(key, room);
        RoomAssembler.validate(server.overworld(), candidate.values());
        RoomStore.validate(room);
        return Map.copyOf(candidate);
    }

    public static void check(MinecraftServer server, RoomSnapshot room) throws IOException {
        candidate(server, room);
    }

    public static List<String> validateAll(MinecraftServer server) {
        var rooms = new TreeMap<String, RoomSnapshot>();
        var errors = new java.util.ArrayList<String>();
        java.util.Set<String> deleted;
        try { deleted = new RoomStore(root(server)).deleted(); }
        catch (IOException error) { return List.of("Cannot read deleted structures: " + error.getMessage()); }
        var resources = server.getResourceManager().listResources("structures",
                id -> id.getNamespace().equals(Avarice.MODID) && id.getPath().endsWith(".json"));
        for (var entry : resources.entrySet()) {
            if (deleted.contains(entry.getKey().getPath().substring("structures/".length(), entry.getKey().getPath().length() - ".json".length()))) continue;
            try (var reader = entry.getValue().openAsReader()) {
                var room = RoomStore.readJson(reader);
                rooms.put(key(room), room);
            } catch (RuntimeException | IOException exception) {
                errors.add(entry.getKey() + ": " + exception.getMessage());
            }
        }
        var writable = root(server);
        if (Files.isDirectory(writable)) {
            try (var files = Files.walk(writable)) {
                for (var file : files.filter(Files::isRegularFile).sorted().toList()) {
                    if (!file.toString().endsWith(".room.gz") && !file.toString().endsWith(".json")) continue;
                    String relative = writable.relativize(file).toString().replace('\\', '/');
                    if (deleted.contains(relative.substring(0, relative.length() - (relative.endsWith(".json") ? ".json".length() : ".room.gz".length())))) continue;
                    try {
                        var room = file.toString().endsWith(".room.gz") ? RoomStore.read(file)
                                : RoomStore.readJson(Files.newBufferedReader(file));
                        rooms.put(key(room), room);
                    } catch (RuntimeException | IOException exception) {
                        errors.add(file + ": " + exception.getMessage());
                    }
                }
            } catch (IOException exception) {
                errors.add(writable + ": " + exception.getMessage());
            }
        }
        try {
            RoomAssembler.validate(server.overworld(), rooms.values());
        } catch (RuntimeException exception) {
            errors.add("catalogue: " + exception.getMessage());
        }
        return List.copyOf(errors);
    }

    public static void publish(MinecraftServer server, RoomSnapshot room, Runnable complete,
                               java.util.function.Consumer<String> failed) throws IOException {
        var catalogue = prepareSave(server, room);
        var store = new RoomStore(root(server));
        WRITING.add(server);
        java.util.concurrent.CompletableFuture.runAsync(() -> {
            try {
                store.save(room);
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }, net.minecraft.util.Util.ioPool()).whenComplete((ignored, failure) -> server.execute(() -> {
            WRITING.remove(server);
            if (failure == null) {
                CATALOGUES.put(server, catalogue);
                complete.run();
            } else {
                failed.accept(failure.getCause() == null ? failure.getMessage() : failure.getCause().getMessage());
            }
        }));
    }

    private static void requireIdle(MinecraftServer server) throws IOException {
        if (WRITING.contains(server)) throw new IOException("Wait for the current structure save to finish");
    }

    public static void delete(MinecraftServer server, RoomType type, String id) throws IOException {
        requireIdle(server);
        rooms(server);
        var catalogue = new TreeMap<>(CATALOGUES.get(server));
        String key = type.id() + "/" + id;
        catalogue.remove(key);
        try { RoomAssembler.validate(server.overworld(), catalogue.values()); }
        catch (IllegalArgumentException error) { throw new IOException("Cannot delete " + key + " until dependent structure markers are updated: " + error.getMessage(), error); }
        new RoomStore(root(server)).delete(type, id);
        CATALOGUES.put(server, Map.copyOf(catalogue));
    }

    private static Map<String, RoomSnapshot> prepareSave(MinecraftServer server, RoomSnapshot room) throws IOException {
        requireIdle(server);
        return candidate(server, room);
    }

    public static int migrate(MinecraftServer server) throws IOException {
        var legacy = server.getWorldPath(LevelResource.ROOT).resolve("config/avarice-dev/rooms");
        if (!Files.isDirectory(legacy)) return 0;
        int count = 0;
        try (var files = Files.list(legacy)) {
            for (var file : files.filter(path -> path.toString().endsWith(".json")).sorted().toList()) {
                var old = RoomStore.readLegacy(file);
                var name = old.definition().id().replaceAll("[^a-z0-9_]", "_");
                var def = old.definition().named("legacy", name, "01");
                if (rooms(server).stream().anyMatch(room -> key(room).equals(def.type().id() + "/" + def.id()))) continue;
                var converted = new RoomSnapshot(def, old.blocks());
                var updated = prepareSave(server, converted);
                new RoomStore(root(server)).save(converted);
                CATALOGUES.put(server, updated);
                count++;
            }
        }
        return count;
    }

    public static Path export(MinecraftServer server, RoomType type, String id) throws IOException {
        var room = get(server, type, id);
        var destination = server.getServerDirectory().resolve("avarice/exports/data/avarice/structures").resolve(key(room) + ".json");
        Files.createDirectories(destination.getParent());
        var gson = new com.google.gson.Gson();
        var metadata = gson.toJsonTree(room.definition()).getAsJsonObject();
        String header = new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(metadata);
        try (var writer = Files.newBufferedWriter(destination, java.nio.file.StandardOpenOption.CREATE_NEW)) {
            writer.write(header.substring(0, header.length() - 2));
            writer.write(",\n  \"blocks\": [");
            boolean first = true;
            for (var block : room.blocks()) {
                if (!first) writer.write(",");
                writer.write("\n    ");
                var entry = gson.toJsonTree(block).getAsJsonObject();
                entry.add("palette", entry.remove("paletteIndex"));
                writer.write(gson.toJson(entry));
                first = false;
            }
            writer.write("\n  ]\n}\n");
        }
        return destination;
    }

    public static String key(RoomSnapshot room) {
        var def = room.definition();
        if (!def.id().equals(RoomDefinition.id(def.theme(), def.name(), def.variant()))) {
            throw new IllegalArgumentException("Filename ID must match theme-name-variant: " + def.id());
        }
        return def.type().id() + "/" + def.id();
    }
}
