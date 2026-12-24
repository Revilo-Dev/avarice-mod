package com.revilodev.avarice.dungeon;

import com.revilodev.avarice.room.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

public final class Bedrock {
    private final List<Selection> interiors;
    private final Selection bounds;
    public Bedrock(List<RoomPlacement> rooms, List<RoomLink> links) {
        if (rooms.isEmpty()) throw new IllegalArgumentException("bedrock needs structure bounds");
        var protectedAreas = new ArrayList<Selection>();
        for (var room : rooms) protectedAreas.add(new Selection(room.origin(), room.end()));
        for (var link : links) {
            var marker = link.from().room().definition().markers().stream().filter(value -> value.type() == RoomMarkerType.CONNECTION
                    && link.path().contains(link.from().at(value))).findFirst().orElse(null);
            if (marker == null) throw new IllegalArgumentException("connection has no source doorway");
            var direction = Direction.byName(link.from().rotation().facing(marker.facing()));
            int half = marker.openingWidth() / 2;
            for (var point : link.path()) {
                var first = point.offset(-Math.abs(direction.getStepZ()) * half, 0, -Math.abs(direction.getStepX()) * half);
                var last = first.offset(Math.abs(direction.getStepZ()) * (marker.openingWidth() - 1), marker.openingHeight() - 1,
                        Math.abs(direction.getStepX()) * (marker.openingWidth() - 1));
                protectedAreas.add(new Selection(first, last));
            }
        }
        interiors = List.copyOf(protectedAreas);
        var min = new BlockPos(interiors.stream().mapToInt(area -> area.min().getX()).min().orElseThrow() - 1,
                interiors.stream().mapToInt(area -> area.min().getY()).min().orElseThrow() - 1,
                interiors.stream().mapToInt(area -> area.min().getZ()).min().orElseThrow() - 1);
        var max = new BlockPos(interiors.stream().mapToInt(area -> area.max().getX()).max().orElseThrow() + 1,
                interiors.stream().mapToInt(area -> area.max().getY()).max().orElseThrow() + 1,
                interiors.stream().mapToInt(area -> area.max().getZ()).max().orElseThrow() + 1);
        bounds = new Selection(min, max);
    }
    public Selection bounds() { return bounds; }
    public boolean protectedSpace(BlockPos pos) { return interiors.stream().anyMatch(area -> area.contains(pos)); }
    public RoomTasks.Step place(ServerLevel level) {
        var min = bounds.min(); var max = bounds.max();
        return new RoomTasks.Step() {
            private int x = min.getX(), y = min.getY(), z = min.getZ();
            private List<Selection> column;
            @Override public boolean advance() {
                if (z > max.getZ()) return true;
                if (column == null) {
                    int columnX = x, columnZ = z;
                    column = interiors.stream().filter(area -> columnX >= area.min().getX() && columnX <= area.max().getX()
                            && columnZ >= area.min().getZ() && columnZ <= area.max().getZ()).toList();
                }
                int next = y;
                for (var area : column) if (y >= area.min().getY() && y <= area.max().getY()) next = Math.max(next, area.max().getY() + 1);
                if (next != y) y = next;
                else {
                    var pos = new BlockPos(x, y++, z);
                    boolean shell = pos.getX() == min.getX() || pos.getX() == max.getX() || pos.getY() == min.getY() || pos.getY() == max.getY()
                            || pos.getZ() == min.getZ() || pos.getZ() == max.getZ();
                    if (shell || level.getBlockState(pos).isAir()) level.setBlock(pos, Blocks.BEDROCK.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS);
                }
                if (y > max.getY()) {
                    y = min.getY(); column = null;
                    if (++x > max.getX()) { x = min.getX(); z++; }
                }
                return z > max.getZ();
            }
        };
    }
}
