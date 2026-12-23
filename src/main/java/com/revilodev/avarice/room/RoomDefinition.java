package com.revilodev.avarice.room;

import java.util.List;

public record RoomDefinition(
        int formatVersion,
        String id,
        RoomType type,
        int width,
        int height,
        int depth,
        int originX,
        int originY,
        int originZ,
        List<String> palette,
        List<RoomMarker> markers,
        List<RoomRotation> allowedRotations,
        List<String> tags,
        int selectionWeight,
        String theme,
        String name,
        String variant
) {
    public static final int FORMAT_VERSION = 1;

    public RoomDefinition {
        if (formatVersion != FORMAT_VERSION) throw new IllegalArgumentException("unsupported room format " + formatVersion);
        if (id == null || id.isBlank()) throw new IllegalArgumentException("room id is required");
        if (type == null) throw new IllegalArgumentException("room type is required");
        if (width < 1 || height < 1 || depth < 1) throw new IllegalArgumentException("room dimensions must be positive");
        if (palette == null || palette.isEmpty()) throw new IllegalArgumentException("room palette is required");
        if (markers == null || allowedRotations == null || tags == null) throw new IllegalArgumentException("room collections are required");
        palette = List.copyOf(palette);
        markers = List.copyOf(markers);
        allowedRotations = List.copyOf(allowedRotations);
        tags = List.copyOf(tags);
        if (allowedRotations.isEmpty()) throw new IllegalArgumentException("At least one rotation is required");
        if (!contains(originX, originY, originZ, width, height, depth)) throw new IllegalArgumentException("Origin is outside the structure");
        if (selectionWeight < 1) throw new IllegalArgumentException("selection weight must be positive");
        long players = markers.stream().filter(RoomMarker::playerSpawn).count();
        if (players > 0 && type != RoomType.ENTRY_ROOM) throw new IllegalArgumentException("Player spawn markers are only allowed in entry rooms: " + id);
        if (players > 1) throw new IllegalArgumentException("Entry room " + id + " has " + players + " player spawn markers; keep exactly one");
    }

    public RoomDefinition(int version, String id, RoomType type, int width, int height, int depth,
                          int originX, int originY, int originZ, List<String> palette, List<RoomMarker> markers,
                          List<RoomRotation> rotations, List<String> tags, int weight) {
        this(version, id, type, width, height, depth, originX, originY, originZ, palette, markers, rotations, tags, weight, null, null, null);
    }

    public static String id(String theme, String name, String variant) {
        for (String part : new String[]{theme, name, variant}) {
            if (part == null || !part.matches("[a-z0-9][a-z0-9_-]{0,30}")) {
                throw new IllegalArgumentException("Use lowercase letters, numbers, underscores or hyphens for theme, name and variant");
            }
        }
        return theme + "-" + name + "-" + variant;
    }

    public RoomDefinition named(String theme, String name, String variant) {
        return new RoomDefinition(formatVersion, id(theme, name, variant), type, width, height, depth,
                originX, originY, originZ, palette, markers, allowedRotations, tags, selectionWeight, theme, name, variant);
    }

    public boolean contains(int x, int y, int z) {
        return contains(x, y, z, width, height, depth);
    }

    public net.minecraft.core.BlockPos spawn() {
        return markers.stream().filter(RoomMarker::playerSpawn).findFirst()
                .map(marker -> new net.minecraft.core.BlockPos(marker.x(), marker.y(), marker.z()))
                .orElseGet(() -> new net.minecraft.core.BlockPos(originX, originY, originZ));
    }

    private static boolean contains(int x, int y, int z, int width, int height, int depth) {
        return x >= 0 && x < width && y >= 0 && y < height && z >= 0 && z < depth;
    }

    public long volume() {
        return Math.multiplyExact(Math.multiplyExact((long) width, height), depth);
    }

    public boolean allows(RoomRotation rotation) {
        return allowedRotations.contains(rotation);
    }
}
