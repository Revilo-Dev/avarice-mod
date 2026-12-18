package com.revilodev.avarice.room;

import java.util.List;

public final class MiniStructures {
    private MiniStructures() { }
    public static boolean selected(RoomMarker marker) { return marker.type() == RoomMarkerType.POINT_OF_INTEREST && marker.dataId().startsWith("structure:"); }
    public static boolean matches(RoomDefinition definition, String selector) {
        if (definition.type() != RoomType.MINI_STRUCTURE) return false;
        String key = selector.substring("structure:".length());
        return key.equals("any") || key.startsWith("group:") && definition.tags().contains(key.substring(6))
                || key.equals(definition.type().id() + "/" + definition.id());
    }
    public static List<RoomSnapshot> candidates(List<RoomSnapshot> rooms, String selector) {
        return rooms.stream().filter(room -> matches(room.definition(), selector)).sorted(java.util.Comparator.comparing(RoomLibrary::key)).toList();
    }
}
