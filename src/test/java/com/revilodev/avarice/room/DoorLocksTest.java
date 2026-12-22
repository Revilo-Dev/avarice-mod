package com.revilodev.avarice.room;

import com.google.gson.Gson;
import com.revilodev.avarice.dungeon.FloorKeys;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class DoorLocksTest {
    private static final Gson GSON = new Gson();
    private static RoomMarker door(int x, String facing, boolean locked) {
        return new RoomMarker(RoomMarkerType.CONNECTION, x, 0, 0, facing, "", "door", 1, 2, 0, 0, "any", 25, locked);
    }
    private static FloorLayout layout(boolean first, boolean opposite, boolean second, boolean loot) {
        var a = new java.util.ArrayList<RoomMarker>();
        a.add(door(1, "east", first));
        if (loot) a.add(new RoomMarker(RoomMarkerType.LOOT_SPAWN, 0, 1, 1, "north", "", "", 1, 1));
        var entry = room("entry", RoomType.ENTRY_ROOM, 0, a);
        var middle = room("middle", RoomType.ROOM, 2, List.of(door(0, "west", opposite), door(1, "east", second)));
        var boss = room("boss", RoomType.BOSS_ROOM, 4, List.of(door(0, "west", false)));
        return new FloorLayout(List.of(entry, middle, boss), List.of(
                new RoomLink(entry, middle, List.of(new BlockPos(1, 0, 0), new BlockPos(2, 0, 0))),
                new RoomLink(middle, boss, List.of(new BlockPos(3, 0, 0), new BlockPos(4, 0, 0)))));
    }
    private static RoomPlacement room(String id, RoomType type, int x, List<RoomMarker> markers) {
        var definition = new RoomDefinition(1, id, type, 2, 3, 2, 0, 0, 0, List.of("minecraft:stone"), markers, List.of(RoomRotation.NONE), List.of(), 1).named("test", id, "01");
        return new RoomPlacement(new RoomSnapshot(definition, List.of()), new BlockPos(x, 0, 0), RoomRotation.NONE);
    }
    @Test void oldMarkerJsonDefaultsToUnlockedAndNewLocksRoundTrip() {
        var json = GSON.toJsonTree(door(0, "west", false)).getAsJsonObject();
        json.remove("locked");
        assertFalse(GSON.fromJson(json, RoomMarker.class).locked());
        var locked = door(0, "west", true);
        assertEquals(locked, GSON.fromJson(GSON.toJson(locked), RoomMarker.class));
    }
    @Test void chainedLocksGetAllTheirKeysBeforeTheFirstLockedDoor() {
        var layout = layout(true, false, true, true);
        var plan = FloorKeys.plan(layout, layout.rooms());
        assertEquals(2, plan.locks().size());
        assertEquals(List.of(layout.rooms().getFirst()), plan.accessible());
        assertEquals(List.of(new BlockPos(0, 1, 1)), plan.fallback());
        assertTrue(plan.locks().stream().allMatch(lock -> lock.cells().size() == 4));
    }
    @Test void eitherSideCanLockADoorAndBothSidesStillCostOneKey() {
        for (var flags : List.of(new boolean[]{true, false}, new boolean[]{false, true}, new boolean[]{true, true})) {
            var layout = layout(flags[0], flags[1], false, true);
            assertEquals(1, FloorKeys.plan(layout, layout.rooms()).locks().size());
        }
    }
    @Test void unlockedBossDoorsNeedNoKeysOrLootCrates() {
        var layout = layout(false, false, false, false);
        var plan = FloorKeys.plan(layout, layout.rooms());
        assertTrue(plan.locks().isEmpty());
        assertEquals(layout.rooms(), plan.accessible());
    }
    @Test void missingLootBeforeALockReportsTheStructuresAndDoorPositions() {
        var layout = layout(true, false, false, false);
        var error = assertThrows(LayoutFailure.class, () -> FloorKeys.plan(layout, layout.rooms()));
        assertTrue(error.report().contains("before the first locked door"));
        assertTrue(error.report().contains("Locked doors:"));
    }
}
