package com.revilodev.avarice.knowledge;

import static org.junit.jupiter.api.Assertions.*;
import com.mojang.serialization.JsonOps;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;

final class KnowledgeTest {
    @Test void trashUpgradesRequireEachPreviousTier() throws Exception {
        var definitions = definitions();
        var progress = new KnowledgeData.Progress(5, Set.of());
        assertNull(KnowledgeData.research(progress, definitions.find("avarice:salvage_4")));
        for (int tier = 0; tier < 5; tier++) {
            var entry = definitions.find(tier == 0 ? Knowledge.TRASH : "avarice:salvage_" + tier);
            assertNotNull(entry);
            assertEquals("greed", entry.branch());
            progress = KnowledgeData.research(progress, entry);
            assertNotNull(progress);
            assertNull(KnowledgeData.research(progress, entry));
        }
        assertEquals(0, progress.points());
        assertTrue(progress.unlocked().contains("avarice:salvage_4"));
        assertNull(definitions.find("avarice:salvage_5"));
        assertNull(KnowledgeData.research(progress, definitions.find("avarice:salvage_7")));
    }
    private Knowledge definitions() throws Exception {
        return Knowledge.candidate(Files.readString(Path.of(System.getProperty("avarice.projectDir"), "src/main/resources/data/avarice/knowledge/archive.json")), null);
    }

    @Test void newLoreFillsGospelAndDuplicatesGivePoints() throws Exception {
        var definitions = definitions();
        var start = new KnowledgeData.Progress(0, Set.of());
        var first = KnowledgeData.redeem(start, "avarice:margin_note", definitions);
        assertNotNull(first); assertEquals(0, first.points()); assertTrue(first.unlocked().contains("avarice:margin_note"));
        var duplicate = KnowledgeData.redeem(first, "avarice:margin_note", definitions);
        assertEquals(1, duplicate.points()); assertEquals(first.unlocked(), duplicate.unlocked());
        assertNull(KnowledgeData.redeem(start, "avarice:missing", definitions));
    }

    @Test void researchChecksCostsPrerequisitesAndRepeatRequests() throws Exception {
        var definitions = definitions();
        var current = new KnowledgeData.Progress(10, Set.of());
        assertNull(KnowledgeData.research(current, definitions.find("avarice:pouches_ii")));
        for (String id : List.of("avarice:pouches", "avarice:pouches_ii", "avarice:pouches_iii", "avarice:pouches_iv")) {
            var node = definitions.find(id);
            current = KnowledgeData.research(current, node);
            assertNotNull(current);
            assertNull(KnowledgeData.research(current, node));
        }
        assertEquals(0, current.points());
        assertNull(KnowledgeData.research(current, definitions.find(Knowledge.DAYLIGHT)));
    }

    @Test void fullMapRequiresMinimapAndSpendsPointsOnlyOnce() throws Exception {
        var node = definitions().find(Knowledge.FULL_MAP);
        assertTrue(node.researchable());
        assertEquals(List.of(Knowledge.MAP), node.requires());
        assertNull(KnowledgeData.research(new KnowledgeData.Progress(node.cost(), Set.of()), node));
        assertNull(KnowledgeData.research(new KnowledgeData.Progress(node.cost() - 1, Set.of(Knowledge.MAP)), node));
        var result = KnowledgeData.research(new KnowledgeData.Progress(node.cost(), Set.of(Knowledge.MAP)), node);
        assertNotNull(result);
        assertEquals(0, result.points());
        assertTrue(result.unlocked().contains(Knowledge.FULL_MAP));
        assertNull(KnowledgeData.research(result, node));
    }

    @Test void progressionBooksTeachNodesWithoutBecomingCurrency() throws Exception {
        var definitions = definitions();
        var current = new KnowledgeData.Progress(3, Set.of());
        var learned = KnowledgeData.redeem(current, "avarice:archive_access", definitions);
        assertEquals(3, learned.points()); assertTrue(learned.unlocked().contains(Knowledge.POUCHES));
        assertNull(KnowledgeData.redeem(learned, "avarice:archive_access", definitions));
        assertNull(KnowledgeData.redeem(current, Knowledge.POUCHES, definitions));
    }

    @Test void progressAndSurveySurviveCodecRoundTrips() {
        var progress = new KnowledgeData.Progress(42, Set.of(Knowledge.MAP, Knowledge.COMPASS));
        assertEquals(progress, KnowledgeData.Progress.CODEC.parse(JsonOps.INSTANCE,
                KnowledgeData.Progress.CODEC.encodeStart(JsonOps.INSTANCE, progress).getOrThrow()).getOrThrow());
        var discovery = new Survey.Discovery("run/1", List.of(new Survey.Room(0, 0, 0, 10, 6, 12)));
        assertEquals(discovery, Survey.Discovery.CODEC.parse(JsonOps.INSTANCE,
                Survey.Discovery.CODEC.encodeStart(JsonOps.INSTANCE, discovery).getOrThrow()).getOrThrow());
    }

    @Test void invalidReloadKeepsPreviousAndInitialInvalidDataFails() throws Exception {
        var previous = definitions();
        assertSame(previous, Knowledge.candidate("{bad", previous));
        assertThrows(IllegalArgumentException.class, () -> Knowledge.candidate("{bad", null));
        var node = previous.find(Knowledge.POUCHES);
        var cyclic = new Knowledge.Entry(node.id(), node.category(), node.title(), node.text(), node.cost(),
                List.of(node.id()), node.reward(), node.dungeonFloor(), node.branch(), "", node.icon(), node.unlockItems());
        assertThrows(IllegalArgumentException.class, () -> new Knowledge(List.of(cyclic)));
        var unknown = new Knowledge.Entry(node.id(), node.category(), node.title(), node.text(), node.cost(),
                List.of("avarice:missing"), node.reward(), node.dungeonFloor(), node.branch(), "", node.icon(), node.unlockItems());
        assertThrows(IllegalArgumentException.class, () -> new Knowledge(List.of(unknown)));
        var duplicateItem = new Knowledge.Entry("avarice:other_pouch", node.category(), node.title(), node.text(), node.cost(),
                List.of(), node.reward(), node.dungeonFloor(), node.branch(), "", node.icon(), node.unlockItems());
        assertThrows(IllegalArgumentException.class, () -> new Knowledge(List.of(node, duplicateItem)));
    }

    @Test void unclaimedGospelTextIsNotSentAndPointOverflowIsRejected() throws Exception {
        var definitions = definitions();
        assertEquals("", definitions.find("avarice:margin_note").visible(false).text());
        assertFalse(definitions.find(Knowledge.POUCHES).visible(false).text().isEmpty());
        assertNull(KnowledgeData.redeem(new KnowledgeData.Progress(Integer.MAX_VALUE, Set.of()), Knowledge.POINT, definitions));
        assertEquals(18, definitions.entries().stream().filter(Knowledge.Entry::researchable).filter(e -> e.category() != Knowledge.Category.BLUEPRINTS).count());
    }
    @Test void blueprintsAreFoundAndRedeemedInsteadOfResearched() throws Exception {
        var definitions = definitions();
        for (var type : com.revilodev.avarice.workshop.Crafting.WEAPONS) {
            var entry = definitions.find("avarice:blueprint_" + type);
            assertNotNull(entry);
            assertEquals(Knowledge.Category.BLUEPRINTS, entry.category());
            assertEquals("", entry.branch());
            assertFalse(entry.researchable());
            assertTrue(entry.dungeonFloor() > 0);
            assertNull(KnowledgeData.research(new KnowledgeData.Progress(1000, Set.of()), entry));
            var learned = KnowledgeData.redeem(new KnowledgeData.Progress(0, Set.of()), entry.id(), definitions);
            assertEquals(Set.of(entry.id()), learned.unlocked());
            assertEquals(0, learned.points());
        }
    }
}
