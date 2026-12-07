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
        int selectionWeight
) {
    public static final int FORMAT_VERSION = 1;

    public RoomDefinition {
        if (formatVersion != FORMAT_VERSION) throw new IllegalArgumentException("unsupported room format " + formatVersion);
        if (id == null || id.isBlank()) throw new IllegalArgumentException("room id is required");
        if (type == null) throw new IllegalArgumentException("room type is required");
        if (width < 1 || height < 1 || depth < 1) throw new IllegalArgumentException("room dimensions must be positive");
        if (palette == null || palette.isEmpty()) throw new IllegalArgumentException("room palette is required");
        if (markers == null || allowedRotations == null || tags == null) throw new IllegalArgumentException("room collections are required");
        if (selectionWeight < 1) throw new IllegalArgumentException("selection weight must be positive");
    }

    public long volume() {
        return Math.multiplyExact(Math.multiplyExact((long) width, height), depth);
    }

    public boolean allows(RoomRotation rotation) {
        return allowedRotations.contains(rotation);
    }
}
