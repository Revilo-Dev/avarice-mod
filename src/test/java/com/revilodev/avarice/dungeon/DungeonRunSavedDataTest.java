package com.revilodev.avarice.dungeon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import com.revilodev.avarice.world.AvariceDimensions;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

final class DungeonRunSavedDataTest {
    @Test
    void codecPreservesRunIdentityAllocationAndParticipants() {
        UUID playerId = UUID.randomUUID();
        DungeonLocation location = DungeonLocation.at(AvariceDimensions.ABYSS, new BlockPos(0, 65, 0), 180.0F);
        DungeonRun run = DungeonRun.create(playerId, 7, location, location, 25)
                .changeStatus(DungeonRunStatus.PREPARING, 26)
                .beginFloorTransition(1, 27)
                .completeFloorTransition(28);
        DungeonRunSavedData original = new DungeonRunSavedData();
        original.put(run);
        var deck = new DungeonDeck.RunState(playerId, java.util.Set.of(playerId));
        DungeonDeck.addCard(deck, DungeonDeck.pullCard(net.minecraft.util.RandomSource.create(1), DungeonDeck.Rarity.LEGENDARY));
        var snapshot = DungeonDeck.snapshot(run.runId(), deck);
        original.saveDeck(snapshot);
        original.markAbyssInitialized();
        original.markAbyssEnvironmentSanitized();
        original.markAbyssDoorwayBuilt();
        original.markAbyssDoorwayCentered();

        JsonElement encoded = DungeonRunSavedData.CODEC.encodeStart(JsonOps.INSTANCE, original).getOrThrow();
        DungeonRunSavedData decoded = DungeonRunSavedData.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow();
        DungeonRun restored = decoded.get(run.runId()).orElseThrow();

        assertEquals(run.runId(), restored.runId());
        assertEquals(run.instanceId(), restored.instanceId());
        assertEquals(7, restored.allocationSlot());
        assertTrue(restored.participants().contains(playerId));
        assertTrue(decoded.abyssInitialized());
        assertTrue(decoded.abyssEnvironmentSanitized());
        assertTrue(decoded.abyssDoorwayBuilt());
        assertTrue(decoded.abyssDoorwayCentered());
        assertEquals(snapshot, decoded.deck(run.runId()).orElseThrow());
        decoded.put(restored.terminate(DungeonRunStatus.COMPLETED, 29));
        assertTrue(decoded.deck(run.runId()).isEmpty());
    }
    @org.junit.jupiter.api.Test void oldWorldsReceiveTheNewDoorwayOnce() {
        var old = com.google.gson.JsonParser.parseString("{\"runs\":[],\"abyss_initialized\":true}");
        var data = DungeonRunSavedData.CODEC.parse(JsonOps.INSTANCE, old).getOrThrow();
        assertFalse(data.abyssDoorwayBuilt());
        data.markAbyssDoorwayBuilt();
        assertTrue(data.abyssDoorwayBuilt());
    }
    @Test void previouslyBuiltDoorwaysStillMoveToTheOrigin() {
        var old = com.google.gson.JsonParser.parseString("{\"abyss_doorway_built\":true}");
        var data = DungeonRunSavedData.CODEC.parse(JsonOps.INSTANCE, old).getOrThrow();
        assertTrue(data.abyssDoorwayBuilt());
        assertFalse(data.abyssDoorwayCentered());
        data.markAbyssDoorwayCentered();
        var encoded = DungeonRunSavedData.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow();
        assertTrue(DungeonRunSavedData.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow().abyssDoorwayCentered());
    }
}
