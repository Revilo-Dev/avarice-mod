# Runic equipment integration

Avarice requires the local Runic 26.3-neo-5.3 build, Aura 26.3-neo-7 and LevelUP 26.3-neo-6.0. NeoForge is aligned to 26.3.0.119. Runic classes are never bundled into Avarice.

Build `C:/Users/revil/IdeaProjects/RUNIC-Enhanced` with `gradlew.bat build`, then install `build/libs/runic-26.3-neo-5.3.jar` as `run/mods/runic-26.3-neo-5.3.jar` in Avarice before building. The same version must be installed on clients and servers. The original 5.2 development jar is preserved in `run/mods/.validation-disabled`. The 5.3 API and synchronized components distinguish inherent loadout bonuses from applied runes; 5.2 cannot provide that behavior.

## Data and behavior

Server datapacks override `data/avarice/runic/`. The twelve loadout JSON files are the single source for menus and grants. The opening allocations supplied for this task replace the older Java numbers. Existing armor totals, base resistance and knockback values, utilities, supplies and ammunition remain. Base armor replaces native armor through a stable offset that survives Runic attribute rebuilds. Armor shares are 18/40/30/12 percent.

Loadout bonuses are inherent: they consume neither rune slots nor Runic enhancement power budget. Later runes use Runic's normal stacking and cap rules on the added values. Percentage fractions are converted once without rounding small chances up to whole percentages. Draw speed is converted too because the current Runic API stores percentage points. Fangs, undead damage and durability retain the supplied source numbers. Aura uses chest-only ADD_VALUE modifiers; its ability power starts at 1, so +0.75 produces 1.75. Spellblade's former Magic bonus now targets Blood as requested.

Movement speed is boots-only and jump height is leggings-only. Melee loadout weapons accept the supplied defensive stats; ranged weapons accept draw speed and power. Minecraft power is explicitly supported on crossbows for Marksman. Other enchantments follow their supported-item rules. Absent optional integrations and incompatible optional effects produce diagnostics. `bonus_chance` remains in the data and menu with an unsupported label; no substitute effect is invented.

Loadout weapons begin at Mana Steel and advance to Astrite at floor 10, Lunarium 20, Ignite 30, Iridium 40, Mythril 50, Arcanium 60 and Prismatic Steel 70. The selected build, stats, runes and slot expansions persist. Available material variants are preferred; Avarice material swords provide melee fallbacks. Bows and crossbows keep their available base item while capacity advances.

Dungeon loot weapon capacity is rolled once per stack using `(old material slots + 2) +/- 4`, inclusive:

| Material | Loot range | Fixed loadout capacity |
| --- | --- | --- |
| Mana Steel/default | 3–11 | 7 |
| Elixrite | 4–12 | 8 |
| Astrite | 5–13 | 9 |
| Lunarium | 6–14 | 10 |
| Ignite | 7–15 | 11 |
| Iridium | 8–16 | 12 |
| Mythril | 9–17 | 13 |
| Arcanium | 10–18 | 14 |
| Prismatic Steel | 11–19 | 15 |

Armor capacity is independent: fixed 5 by default, with material overrides of the former 5–13 values. Optional item tags identify materials. Explicit item overrides take precedence. Runic's global disable, blacklist and configured whitelist can override effective capacity; generation never forges used-slot counts to evade them.

Each lootbox retains its former materials with weight 10 per entry. Initial editable additions are random stat runes at weight 5, thorns effect runes at weight 1 and material swords at weight 5, with 0–2 compatible pre-applied runes. These weights are initial balance data, not final economy tuning. Rarity selects box contents independently of weapon capacity. Plain entries produce 1–3 items; runes and prepared weapons produce exactly one. No ordinary weapon affix system existed here, so no extra affix rules were invented.

`/reload` prepares a complete candidate and swaps the immutable snapshot after validation. Invalid JSON, unknown required stats or items, broken pool references and invalid ranges or weights retain the last valid snapshot. Errors include the resource path and offending field or ID. Initial invalid data fails startup. Existing stacks keep stored components. Structural registrations still need a restart. Runic supplies the gear tooltips and its shared slot glyphs.

## Verification

Runic: `gradlew.bat build`.

Focused Avarice checks: `gradlew.bat test --tests com.revilodev.avarice.runic.GearTest --tests com.revilodev.avarice.dungeon.LoadoutPresetRegistryTest`.

Dedicated-server integration check: put the three required jars in `build/runic-check/mods`, then run `gradlew.bat runRunicCheck`. This isolated GameTest server checks all twelve presets, 2,500 loot rolls, component serialization, inherent and applied usage, armor rebuilds, shield and supply placement, capacity persistence, rejected candidates and tier upgrades. Checks are registered only with the validation run's system property.

The full Avarice suite reported `RoomFrameworkTest.branchingFloorProfileScalesRoomCountAndBounds` failing, then stopped producing output and was cancelled. That room test is outside this integration. Optional mod effects require a client/server modpack containing those mods for live validation. Visual tooltip rendering was not inspected in a client.

The isolated server also logs an existing Runic global loot modifier JSON warning and an Abyss initialization error in the GameTest world. Crate generation passed independently; vanilla structure loot injection and the normal Abyss spawn flow were not validated by this harness. The final focused run passed 8 unit tests plus both server GameTests, including all nine material ranges and tier/grant checks.
