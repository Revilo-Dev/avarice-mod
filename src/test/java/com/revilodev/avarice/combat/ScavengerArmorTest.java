package com.revilodev.avarice.combat;

import static org.junit.jupiter.api.Assertions.*;
import com.revilodev.avarice.dungeon.LoadoutModels.LoadoutTheme;
import java.util.Locale;
import org.junit.jupiter.api.Test;

final class ScavengerArmorTest {
    @Test void recognizesEveryCompleteLoadoutSet() {
        for (var theme : LoadoutTheme.values()) {
            String id = theme.name().toLowerCase(Locale.ROOT);
            assertTrue(ScavengerArmor.matching(id, id, id, id));
        }
    }
    @Test void rejectsPartialMixedAndUnrelatedArmor() {
        assertFalse(ScavengerArmor.matching("assassin", "assassin", "assassin", ""));
        assertFalse(ScavengerArmor.matching("assassin", "berserker", "assassin", "assassin"));
        assertFalse(ScavengerArmor.matching("loot", "loot", "loot", "loot"));
        assertFalse(ScavengerArmor.matching("assassin"));
    }
}
