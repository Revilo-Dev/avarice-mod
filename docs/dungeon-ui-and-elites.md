# Dungeon UI and elite encounters

The completion screen reveals text every six ticks, uses tighter row spacing, enlarges its title, and places the current level over a blue-tinted progress bar. Its loot payload contains carried inventory, excluding equipped weapon, utility, armor and offhand slots. The unresearchable trash slot is inactive and its frame and icon are hidden.

Loadout card hovers show five-point Speed, Damage, Power, Defence and Attack Speed comparisons. The four original ratings follow the old Avarice thresholds; Power is a separate rating derived from the configured Aura ability-power bonus. Hovering the lower gear area keeps individual gear previews accessible. Ratings are calculated on the server from the same definitions used for grants.

Weapon entries in `data/avarice/runic/lootboxes/*.json` support `weapon_types`. The bundled entries now select from twelve melee and ranged kinds without increasing the overall weapon-entry weights. Melee materials follow the current loadout bands: Mana Steel at floor 1, Astrite at 10, Lunarium at 20, Ignite at 30, Iridium at 40, Mythril at 50, Arcanium at 60 and Prismatic Steel at 70. Ranged kinds retain their existing base models and compatibility rules. Crate quality is stored as the weapon's vanilla rarity component; legendary and epic both use vanilla Epic because vanilla exposes only four rarity values. Rune capacity and enhancements are assigned after selecting the final base item.

Loadout previews and grants resolve Mana Steel melee items at floor 1. Native battleaxe fallbacks cover tiers absent from Arsenal, with material-scaled base damage. These fallbacks currently use placeholder diamond-axe artwork.

The doorway command accepts a numeric floor or a connection-group ID:

```
/avarice dev structure doorways set 1 minecraft:glass
/avarice dev structure doorways set forgotten_archives_1 minecraft:stone_bricks
```

Numeric floor settings take priority. Overrides apply to generated closed connections and combat-room closures. Combat closures restore their original blocks when the room is cleared or its run is removed. Changing an override while an encounter is active also updates its closed doorways. Entering `doorways set` without arguments displays usage. The command remains restricted to development mode and the existing command permission.

Dungeon blocks can be mined without the previous Paxel-only generated-block restriction. Weapon-slot restrictions remain in effect.

The Abyss renderer now draws a separate `daylight_sky` shader first, then the translucent mist. The generator transition opens the mist's alpha to expose the blue sky and sun rather than another opaque mist layer.

Elite selection has a reloadable base chance in `data/avarice/combat/elites.json`, initially 0.05. The new Elite Encounters booster card adds five percentage points per copy for newly spawned room mobs, capped at 100 percent. Existing card ordinals are preserved. Elites receive a persistent 1.15 scale multiplier, visible Elite names and a dark-red legendary-style name shimmer. No additional elite health, damage or rewards are implied.

Verification passed 24 unit tests and both server game tests, including command parsing, elite scaling and idempotency, booster inclusion, rating differences, Mana Steel starting equipment, weapon diversity, crate rarity and floor-material selection. A copied client loaded and rendered the dungeon without shader compile errors. Full visual inspection was blocked by missing desktop automation runtime modules, so the appearance of the new death layout, hover rows and daylight opening still needs a live review.
