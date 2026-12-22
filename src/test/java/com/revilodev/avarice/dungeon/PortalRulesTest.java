package com.revilodev.avarice.dungeon;

import com.revilodev.avarice.room.*;
import java.util.*;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class PortalRulesTest {
    @Test void leavingLeaderTransfersTheDeckWithoutResettingItsCards() {
        var owner = UUID.randomUUID();
        var other = UUID.randomUUID();
        var state = new DungeonDeck.RunState(owner, Set.of(owner, other));
        var cards = List.of(new DungeonDeck.Card(DungeonDeck.Rarity.LEGENDARY, DungeonDeck.CardType.PLAYER_HEALTH, null));
        DungeonDeck.restore(state, new DungeonDeck.Snapshot(UUID.randomUUID(), List.of(), cards, Map.of(owner.toString(), "reaper", other.toString(), "knight"), DungeonDeck.Phase.ACTIVE, false, 0), RandomSource.create(1));
        state.removeParticipant(owner);
        assertEquals(other, state.ownerId());
        assertEquals(Set.of(other), state.participants());
        assertEquals(cards, state.cards());
        assertEquals("knight", state.activeLoadouts().get(other));
        assertFalse(state.activeLoadouts().containsKey(owner));
    }
    @Test void prebuiltPortalDetectionRequiresAnActualBlockAndAcceptsStateProperties() {
        var definition = new RoomDefinition(1, "portal-test", RoomType.EXIT_ROOM, 2, 2, 2, 0, 0, 0,
                List.of("minecraft:air", "avarice:next_floor[axis=z]", "avarice:dungeon_exit"), List.of(), List.of(RoomRotation.NONE), List.of(), 1);
        var room = new RoomSnapshot(definition, List.of(new RoomBlock(0, 0, 0, 1, "")));
        assertTrue(room.hasBlock("avarice:next_floor"));
        assertFalse(room.hasBlock("avarice:dungeon_exit"));
        assertFalse(room.hasBlock("avarice:next"));
    }
}
