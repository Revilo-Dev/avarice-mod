package com.revilodev.avarice.room;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

public final class RoomStore {
    private static final String MAGIC = "AVARICE_STRUCTURE";
    private static final String LEGACY_MAGIC = "AVARICE_ROOM_PAYLOAD";
    private static final Gson GSON = new Gson();
    static final int MAX_BLOCKS = 4_000_000;
    private final Path root;

    public RoomStore(Path root) { this.root = root; }

    public void save(RoomSnapshot room) throws IOException {
        validate(room);
        var definition = room.definition();
        Path target = path(definition.type(), definition.id());
        Files.createDirectories(target.getParent());
        Path temporary = Files.createTempFile(target.getParent(), ".structure-", ".tmp");
        try {
            try (var out = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(temporary))))) {
                out.writeUTF(MAGIC);
                out.writeInt(1);
                writeText(out, GSON.toJson(definition));
                out.writeInt(room.blocks().size());
                for (var block : room.blocks()) {
                    out.writeInt(block.x());
                    out.writeInt(block.y());
                    out.writeInt(block.z());
                    out.writeInt(block.paletteIndex());
                    writeText(out, block.blockEntityData());
                }
            }
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            Files.deleteIfExists(target.resolveSibling(definition.id() + ".deleted"));
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    public RoomSnapshot load(String id) throws IOException {
        for (var type : RoomType.values()) {
            var file = path(type, id);
            if (Files.isRegularFile(file)) return read(file);
        }
        throw new IOException("Unknown structure " + id);
    }

    Path path(RoomType type, String id) {
        if (!id.matches("[a-z0-9][a-z0-9_-]{0,95}")) throw new IllegalArgumentException("Invalid structure ID " + id);
        return root.resolve(type.id()).resolve(id + ".room.gz");
    }

    public java.util.Set<String> deleted() throws IOException {
        if (!Files.isDirectory(root)) return java.util.Set.of();
        try (var files = Files.walk(root)) {
            return files.filter(Files::isRegularFile).filter(file -> file.getFileName().toString().endsWith(".deleted"))
                    .map(file -> root.relativize(file).toString().replace('\\', '/'))
                    .map(key -> key.substring(0, key.length() - ".deleted".length())).collect(java.util.stream.Collectors.toUnmodifiableSet());
        }
    }

    public void delete(RoomType type, String id) throws IOException {
        var target = path(type, id).toAbsolutePath().normalize();
        var boundary = root.toAbsolutePath().normalize();
        if (!target.startsWith(boundary)) throw new IOException("Structure path escapes the library");
        Files.createDirectories(boundary);
        Files.createDirectories(target.getParent());
        if (!target.getParent().toRealPath().startsWith(boundary.toRealPath())) throw new IOException("Structure directory escapes the library");
        Files.deleteIfExists(target);
        Files.deleteIfExists(target.resolveSibling(id + ".json"));
        Files.writeString(target.resolveSibling(id + ".deleted"), "", java.nio.file.StandardOpenOption.CREATE,
                java.nio.file.StandardOpenOption.TRUNCATE_EXISTING, java.nio.file.StandardOpenOption.WRITE, java.nio.file.LinkOption.NOFOLLOW_LINKS);
    }

    static RoomSnapshot read(Path file) throws IOException {
        try (var in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(file))))) {
            if (!MAGIC.equals(in.readUTF()) || in.readInt() != 1) throw new IOException("Unsupported structure payload");
            var definition = GSON.fromJson(readText(in), RoomDefinition.class);
            var blocks = readBlocks(in, false);
            if (in.read() != -1) throw new IOException("Unexpected trailing structure data");
            return checked(definition, blocks);
        }
    }

    static RoomSnapshot readJson(Reader reader) {
        var json = GSON.fromJson(reader, JsonObject.class);
        var definition = GSON.fromJson(json, RoomDefinition.class);
        var payload = json.getAsJsonArray("blocks");
        if (payload.size() > MAX_BLOCKS) throw new IllegalArgumentException("Structure block budget exceeded");
        var blocks = new ArrayList<RoomBlock>();
        for (var element : payload) {
            var block = element.getAsJsonObject();
            blocks.add(new RoomBlock(block.get("x").getAsInt(), block.get("y").getAsInt(), block.get("z").getAsInt(),
                    block.get("palette").getAsInt(), block.has("blockEntityData") ? block.get("blockEntityData").getAsString() : ""));
        }
        return checked(definition, blocks);
    }

    static RoomSnapshot readLegacy(Path metadata) throws IOException {
        try (var reader = Files.newBufferedReader(metadata)) {
            var json = GSON.fromJson(reader, JsonObject.class);
            var definition = GSON.fromJson(json, RoomDefinition.class);
            String name = metadata.getFileName().toString();
            String payload = name.substring(0, name.length() - 5) + ".payload.gz";
            if (!json.get("payload").getAsString().equals(payload)) throw new IOException("Invalid legacy payload name");
            try (var in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(metadata.resolveSibling(payload)))))) {
                if (!LEGACY_MAGIC.equals(in.readUTF()) || in.readInt() != 1) throw new IOException("Unsupported legacy payload");
                if (in.readInt() != definition.palette().size()) throw new IOException("Legacy palette size mismatch");
                for (var state : definition.palette()) if (!in.readUTF().equals(state)) throw new IOException("Legacy palette mismatch");
                return checked(definition, readBlocks(in, true));
            }
        }
    }

    private static List<RoomBlock> readBlocks(DataInputStream in, boolean legacy) throws IOException {
        int count = in.readInt();
        if (count < 0 || count > MAX_BLOCKS) throw new IOException("Invalid structure block count " + count);
        var blocks = new ArrayList<RoomBlock>();
        for (int i = 0; i < count; i++) {
            blocks.add(new RoomBlock(in.readInt(), in.readInt(), in.readInt(), in.readInt(), legacy ? in.readUTF() : readText(in)));
        }
        return List.copyOf(blocks);
    }

    private static String readText(DataInputStream in) throws IOException {
        int length = in.readInt();
        if (length < 0 || length > 16_777_216) throw new IOException("Invalid structure text length");
        byte[] bytes = in.readNBytes(length);
        if (bytes.length != length) throw new IOException("Truncated structure");
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private static void writeText(DataOutputStream out, String value) throws IOException {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > 16_777_216) throw new IOException("Structure text is too large");
        out.writeInt(bytes.length);
        out.write(bytes);
    }

    private static RoomSnapshot checked(RoomDefinition definition, List<RoomBlock> blocks) {
        var room = new RoomSnapshot(definition, List.copyOf(blocks));
        validate(room);
        return room;
    }

    static void validate(RoomSnapshot room) {
        var def = room.definition();
        if (room.blocks().size() > def.volume() || room.blocks().size() > MAX_BLOCKS) {
            throw new IllegalArgumentException("Structure block budget exceeded");
        }
        var positions = new HashSet<Long>();
        for (var block : room.blocks()) {
            if (!def.contains(block.x(), block.y(), block.z()) || block.paletteIndex() < 0 || block.paletteIndex() >= def.palette().size()) {
                throw new IllegalArgumentException("Invalid block in " + def.id() + " at " + block.x() + "," + block.y() + "," + block.z());
            }
            if (!positions.add(((long) block.y() * def.depth() + block.z()) * def.width() + block.x())) {
                throw new IllegalArgumentException("Duplicate block in " + def.id());
            }
        }
        positions.clear();
        for (var marker : def.markers()) {
            if (!def.contains(marker.x(), marker.y(), marker.z())) throw new IllegalArgumentException("Marker is outside " + def.id());
            if (!positions.add(((long) marker.y() * def.depth() + marker.z()) * def.width() + marker.x())) {
                throw new IllegalArgumentException("Duplicate marker in " + def.id());
            }
        }
    }
}
