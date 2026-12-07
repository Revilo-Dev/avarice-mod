package com.revilodev.avarice.room;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

public final class RoomStore {
    private static final int PAYLOAD_VERSION = 1;
    private static final String MAGIC = "AVARICE_ROOM_PAYLOAD";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final Path root;

    public RoomStore(Path root) {
        this.root = root;
    }

    public void save(RoomSnapshot snapshot) throws IOException {
        validate(snapshot);
        Files.createDirectories(root);
        String safeId = safeId(snapshot.definition().id());
        Path metadata = root.resolve(safeId + ".json");
        Path payload = root.resolve(safeId + ".payload.gz");
        Path metadataTemp = root.resolve(safeId + ".json.tmp");
        Path payloadTemp = root.resolve(safeId + ".payload.gz.tmp");
        try {
            writePayload(payloadTemp, snapshot);
            JsonObject json = JsonParser.parseString(GSON.toJson(snapshot.definition())).getAsJsonObject();
            json.addProperty("payload", payload.getFileName().toString());
            try (var writer = new OutputStreamWriter(Files.newOutputStream(metadataTemp), StandardCharsets.UTF_8)) {
                GSON.toJson(json, writer);
            }
            move(payloadTemp, payload);
            move(metadataTemp, metadata);
        } catch (IOException | RuntimeException exception) {
            Files.deleteIfExists(metadataTemp);
            Files.deleteIfExists(payloadTemp);
            throw exception;
        }
    }

    public RoomSnapshot load(String id) throws IOException {
        String safeId = safeId(id);
        Path metadata = root.resolve(safeId + ".json");
        JsonObject json;
        try (var reader = new InputStreamReader(Files.newInputStream(metadata), StandardCharsets.UTF_8)) {
            json = JsonParser.parseReader(reader).getAsJsonObject();
        }
        String payloadName = json.get("payload").getAsString();
        if (!safeId.equals(payloadName.replace(".payload.gz", ""))) throw new IOException("room payload path escapes room id");
        RoomDefinition definition = GSON.fromJson(json, RoomDefinition.class);
        List<RoomBlock> blocks = readPayload(root.resolve(payloadName));
        RoomSnapshot snapshot = new RoomSnapshot(definition, blocks);
        validate(snapshot);
        return snapshot;
    }

    private static void writePayload(Path path, RoomSnapshot snapshot) throws IOException {
        try (var output = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(path))))) {
            output.writeUTF(MAGIC);
            output.writeInt(PAYLOAD_VERSION);
            output.writeInt(snapshot.definition().palette().size());
            for (String state : snapshot.definition().palette()) output.writeUTF(state);
            output.writeInt(snapshot.blocks().size());
            for (RoomBlock block : snapshot.blocks()) {
                output.writeInt(block.x());
                output.writeInt(block.y());
                output.writeInt(block.z());
                output.writeInt(block.paletteIndex());
                output.writeUTF(block.blockEntityData());
            }
        }
    }

    private static List<RoomBlock> readPayload(Path path) throws IOException {
        try (var input = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(path))))) {
            if (!MAGIC.equals(input.readUTF())) throw new IOException("invalid room payload magic");
            if (input.readInt() != PAYLOAD_VERSION) throw new IOException("unsupported room payload version");
            int paletteSize = input.readInt();
            if (paletteSize < 1 || paletteSize > 1_000_000) throw new IOException("invalid room palette size");
            for (int index = 0; index < paletteSize; index++) input.readUTF();
            int blockCount = input.readInt();
            if (blockCount < 0 || blockCount > 100_000_000) throw new IOException("invalid room block count");
            List<RoomBlock> blocks = new ArrayList<>(Math.min(blockCount, 1_000_000));
            for (int index = 0; index < blockCount; index++) {
                blocks.add(new RoomBlock(input.readInt(), input.readInt(), input.readInt(), input.readInt(), input.readUTF()));
            }
            return blocks;
        }
    }

    private static void validate(RoomSnapshot snapshot) {
        RoomDefinition definition = snapshot.definition();
        if (snapshot.blocks().size() > definition.volume()) throw new IllegalArgumentException("room contains too many blocks");
        for (RoomBlock block : snapshot.blocks()) {
            if (block.x() >= definition.width() || block.y() >= definition.height() || block.z() >= definition.depth()) throw new IllegalArgumentException("room block is outside dimensions");
            if (block.paletteIndex() < 0 || block.paletteIndex() >= definition.palette().size()) throw new IllegalArgumentException("room block palette index is invalid");
        }
        for (RoomMarker marker : definition.markers()) {
            if (marker.x() < 0 || marker.x() >= definition.width() || marker.y() < 0 || marker.y() >= definition.height() || marker.z() < 0 || marker.z() >= definition.depth()) throw new IllegalArgumentException("room marker is outside dimensions");
        }
    }

    private static String safeId(String id) {
        if (!id.matches("[a-z0-9][a-z0-9._-]*")) throw new IllegalArgumentException("invalid room id");
        return id;
    }

    private static void move(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException exception) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
