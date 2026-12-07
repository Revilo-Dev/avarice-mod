package com.revilodev.avarice.room;

public enum RoomRotation {
    NONE,
    CLOCKWISE_90,
    CLOCKWISE_180,
    COUNTERCLOCKWISE_90;

    public int width(int width, int depth) {
        return this == CLOCKWISE_90 || this == COUNTERCLOCKWISE_90 ? depth : width;
    }

    public int depth(int width, int depth) {
        return this == CLOCKWISE_90 || this == COUNTERCLOCKWISE_90 ? width : depth;
    }

    public int x(int x, int z, int width, int depth) {
        return switch (this) {
            case NONE -> x;
            case CLOCKWISE_90 -> depth - 1 - z;
            case CLOCKWISE_180 -> width - 1 - x;
            case COUNTERCLOCKWISE_90 -> z;
        };
    }

    public int z(int x, int z, int width, int depth) {
        return switch (this) {
            case NONE -> z;
            case CLOCKWISE_90 -> x;
            case CLOCKWISE_180 -> depth - 1 - z;
            case COUNTERCLOCKWISE_90 -> width - 1 - x;
        };
    }

    public String facing(String value) {
        return switch (this) {
            case NONE -> value;
            case CLOCKWISE_90 -> switch (value) {
                case "north" -> "east";
                case "east" -> "south";
                case "south" -> "west";
                case "west" -> "north";
                default -> value;
            };
            case CLOCKWISE_180 -> switch (value) {
                case "north" -> "south";
                case "east" -> "west";
                case "south" -> "north";
                case "west" -> "east";
                default -> value;
            };
            case COUNTERCLOCKWISE_90 -> switch (value) {
                case "north" -> "west";
                case "east" -> "north";
                case "south" -> "east";
                case "west" -> "south";
                default -> value;
            };
        };
    }
}
