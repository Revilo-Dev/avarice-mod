# Runic for Avarice 26.3

This is an implementation specification for bringing Runic equipment generation into Avarice 26.3. It records the actual integration points, data contracts, representative code, resource formats, current preset data, and differences from the old 1.21.1 implementation. The code in this document is a design to implement and compile against the current jars; it is not a claim that Avarice already applies Runic enhancements.

## 1. Version and repository facts

| Project | Location | Current role |
|---|---|---|
| Avarice 26.3 | `C:/Users/revil/Documents/Modding/Mods/avarice-mod` | Target mod |
| Avarice 1.21.1 | `C:/Users/revil/IdeaProjects/Avarice` | Working behavior reference |
| Runic 26.3 | `C:/Users/revil/IdeaProjects/RUNIC-Enhanced` | Current API source |

Runic's `gradle.properties` declares Minecraft 26.3, NeoForge 26.3.0.119, and version `26.3-neo-5.2`. Avarice currently declares NeoForge 26.3.0.114. `avarice-mod/run/mods/runic-26.3-neo-5.2.jar` exists and contains `RunicGear`, `RuneStats`, `RuneSlots`, `RuneItem`, and `ModDataComponents`. Avarice's `build.gradle` does not yet compile against that jar and its mod metadata does not require Runic. Confirm the two NeoForge versions load together; align them if they do not.

In `build.gradle`, use a resolved, reproducible Runic artifact for both compilation and launch. A local development configuration can initially use `compileOnly files('run/mods/runic-26.3-neo-5.2.jar')` because the jar is already in the development mods directory, but a release build needs a declared artifact or documented local installation path. Add `[[dependencies.${mod_id}]]` for `modId="runic"`, `type="required"`, `versionRange="[26.3-neo-5.2,)"`, `ordering="AFTER"`, `side="BOTH"` to the metadata template after verifying the actual mod version comparison. Do not bundle Runic classes into Avarice.

The current 26.3 Minecraft API uses `net.minecraft.resources.Identifier` where the old project uses `ResourceLocation`. Confirm all constructors and component types in the 26.3 source or mappings during implementation. The old `RunicItemSupport.ensureRunicData` belongs to Avarice 1.21.1, not Runic. The current capacity component is `net.revilodev.runic.registry.ModDataComponents.RUNE_SLOTS_CAPACITY.get()`.

## 2. Existing Avarice architecture

`dungeon/LoadoutModels.java` has typed records for a loadout, armor set, stat range, effect range, supplies, ammunition, and a menu `LoadoutOption`. `dungeon/LoadoutPresetRegistry.java` defines twelve presets and creates base item stacks for a menu option. `DungeonDeck.selectLoadout` calls `LoadoutPresetRegistry.grant`. That grant currently binds the items and equips them, but its stat and effect metadata is only used for preview details. It does not apply `RuneStats`, enchantments, or armor base modifiers. Preserve the current shield handling: a secondary or utility shield is equipped in offhand, and its ordinary inventory slot is empty. Preserve the existing utility replenishment and supply placement.

`world/block/LootCrateBlock.java` opens a crate on server interaction or destruction. For each item it calls `loot(rarity, random)`, which delegates to `loot/LootRarityRegistry.randomStack`. The five box rarities are `COMMON`, `UNCOMMON`, `RARE`, `EPIC`, and `LEGENDARY`; item counts are respectively 3–5, 4–6, 5–7, 6–8, and 7–9. After generation, `LootCrateBlock.open` currently sets every output stack's count to 1–3. This must be changed so unique generated gear and nonstackable Runic runes stay at count one. Do not apply a weapon's generated components to a stack of multiple weapons.

`LootRarityRegistry` currently contains hardcoded item ID lists and uniformly picks an available entry in a selected rarity. It has no weapon or rune entry yet. `data/avarice/tags/item/weapons.json` already groups many Avarice and optional Arsenal weapons, and `LootRarity` supplies box rarity weights 55/28/12/4/1. Weapon material rarity and box rarity are separate concepts: one describes the weapon and its rune capacity, while the other selects lootbox contents. Do not conflate them.

## 3. Ownership and storage

| Data | Owner and storage |
|---|---|
| Applied Runic stats | `RuneStats` via `runic:rune_stats` component |
| Applied stat stack counts | Runic `RUNE_STAT_STACKS` component, managed through `RuneStacking` or `RunicGear.addStats` |
| Runic effect enchantments | `DataComponents.ENCHANTMENTS` |
| Vanilla/Aura armor modifiers | `DataComponents.ATTRIBUTE_MODIFIERS` |
| Rolled rune capacity | Runic `RUNE_SLOTS_CAPACITY` component |
| Derived used slots | Runic `RUNE_SLOTS_USED`, updated by `RuneSlots.syncUsedToContents` |
| Loadout/loot identity and generated marker | Avarice's namespaced `DataComponents.CUSTOM_DATA` |
| Bound state | Existing Avarice `dungeon_bound` custom data |
| Name and model | Minecraft name and model components as supported by 26.3 |

`RuneStats.set(stack, stats)` calls `RuneAttributeApplier.rebuild`. That rebuild removes previous Runic attribute modifiers, copies the base item's prototype modifiers, then retains current non-Runic modifiers except vanilla `minecraft:base_*` entries. Avarice armor and Aura modifiers therefore need stable `avarice:` IDs and must not duplicate the prototype armor modifier. After writing Runic stats, inspect the final modifier list. The safest order is to establish the intended base armor override, set Runic stats, then add Aura, and verify the resulting component. A later `RuneStats.set` also rebuilds attributes; its preservation rules must be understood before upgrades modify an equipped loadout.

Runic `RuneSlots.countAppliedEnhancements` derives usage from stat stack counts, Runic effect enchantments, and mythic runes, then caps used slots to capacity. `RuneStacking.count` reports one for a present stat even when stack metadata is absent. For normal rune application, prefer `RunicGear.addStats`, which writes stack counts and synchronizes slots. For fixed loadout base stats, decide explicitly whether they occupy rune slots: if they are meant to be pre-applied runes, count each one; if they are inherent loadout base stats, this requires a Runic API or counting change so used slots do not misleadingly include them. Do not force `RUNE_SLOTS_USED` manually to a value inconsistent with Runic's derived contents.

## 4. Complete generation paths

### Loadout weapon

Create a fresh stack from the chosen base item, mark it dungeon bound, apply 26.3 unbreakable state and empty lore, roll and store the material capacity once, tag its loadout identity, apply its fixed Runic stat pool, apply compatible effects and vanilla enchantments, set its loadout weapon name, synchronize slots, and equip it in the current primary or secondary slot. The current primary and secondary pools are separate; use each one independently. Never call the old normal-loot `DungeonGearRoller.rollWeaponAffixes` on loadout weapons.

### Loadout armor

Create a fresh stack for head, chest, legs, and feet. Bind and prepare each, assign an armor capacity rule separately from weapon capacity, tag identity, apply the piece's share of base armor, apply base resistance and knockback resistance, apply the complete armor Runic stat pool subject to slot restrictions, add chest-only Aura modifiers, apply compatible armor effects, apply Binding Curse only if Avarice has that option, then synchronize slots. Equip completed stacks only after preparation.

### Dungeon loot weapon

Select a weapon from the lootbox's configured item pool. Roll its material rune capacity once, store it on the stack, apply any selected ordinary loot affixes, choose zero or more compatible Runic rune templates from the configured pool, apply them through the real Runic path while capacity remains, then sync usage and bind the item if dungeon gear rules require it. Return exactly one stack with count one. A dropped weapon keeps its capacity, stats, effects, identity, and usage after save/load and data reload.

### Standalone dungeon rune

Select a real Runic stat or effect rune. `RuneItem.createStatRune(random, RuneStatType)` creates an `ENHANCED_RUNE` holding an unresolved stat template. `RuneItem.createEffectRune(holder)` creates an `ENHANCED_RUNE` with the effect enchantment, and returns empty for a disallowed or blacklisted effect. `RuneItem.createRandomStatRune(random)` already applies Runic's available-stat filter and rarity weights. Put the returned item in the lootbox output at count one. Do not invent a parallel Avarice rune item or synthetic NBT.

## 5. New weapon slot allocation

The old 1.21.1 fixed material capacities of 5–13 are superseded for weapons by a random, stored capacity based on material rarity. The requested endpoints are Mana Steel **3–7** and Prismatic Steel **20–35**, both inclusive. The intermediate ranges below are proposed starting balance, since only the endpoints were specified; they can be edited in data. Armor capacity is a separate rule and must not accidentally inherit the weapon ranges. The roll is per generated ItemStack, not per player level and not per tooltip render.

Representative 26.3 assignment logic:

```java
static int ensureWeaponCapacity(ItemStack stack, RandomSource random, CapacityRange range) {
    if (stack.isEmpty()) return 0;
    Integer stored = stack.get(ModDataComponents.RUNE_SLOTS_CAPACITY.get());
    if (stored != null) return stored;
    int capacity = range.min() + random.nextInt(range.max() - range.min() + 1);
    stack.set(ModDataComponents.RUNE_SLOTS_CAPACITY.get(), capacity);
    RuneSlots.syncUsedToContents(stack);
    return capacity;
}
```

This is the central once-only guard. `RuneSlots.capacity(stack)` has precedence rules: global disable, item blacklist, configured whitelist count, stored component, then datapack-derived capacity. A config override may therefore make the effective capacity differ from the stored roll; inspect and document this during validation. Verify that Runic's tooltip and enhancement application support capacities up to 35. The slot glyphs in any Avarice interface must reuse `GearTooltips.SLOT_FILLED` and `GearTooltips.SLOT_EMPTY`.

Suggested resource contract, to implement as a codec-backed reloadable file under `data/avarice/runic/weapon_capacity.json`:

```json
{
  "version": 1,
  "default": { "min": 3, "max": 7 },
  "materials": {
    "mana_steel": { "min": 3, "max": 7 },
    "elixrite": { "min": 5, "max": 10 },
    "astrite": { "min": 7, "max": 13 },
    "lunarium": { "min": 9, "max": 16 },
    "ignite": { "min": 11, "max": 19 },
    "iridium": { "min": 13, "max": 22 },
    "mythril": { "min": 15, "max": 25 },
    "arcanium": { "min": 17, "max": 30 },
    "prismatic_steel": { "min": 20, "max": 35 }
  },
  "item_overrides": {}
}
```

The intermediate values are proposed and should be treated as balance data, while the two endpoints are user specified. Resolve material by explicit item IDs or item tags, including optional Arsenal and Avarice variants, not fragile `path.contains` checks. Reject unassigned known materials during reload; do not treat a zero slot capacity as a valid result for them.

## 6. Stats and compatibility

The old loadout system stores stats through `RuneStats.get`, `single`, `combine`, and `set`. Fixed values have `min == max`; keep all current 26.3 preset values fixed. For a future ranged stat, roll `min + random.nextFloat() * (max - min)`. The old conversion for percent-like IDs is `max(1, ceil(value * 100))`; examples are `.02 -> 2`, `.05 -> 5`, `.09 -> 9`, `.75 -> 75`. Percent-like names contain `chance`, `resistance`, `speed`, `range`, `jump`, `knockback`, or `sweeping`. Flat values such as `health`, `attack_damage`, `toughness`, `fangs`, `power`, and `draw_speed` are not multiplied. Keep any multiplier at 1.0 by default, apply it before conversion, and convert only once. Confirm the actual 26.3 RuneStatType semantics before using old heuristics as a hard rule.

The old armor whitelist is `movement_speed`, `resistance`, `fire_resistance`, `blast_resistance`, `projectile_resistance`, `knockback_resistance`, `health`, `aegis`, `jump_height`, `power`, `ability_power`, `attack_damage`, `attack_speed`, `poison_chance`, `flame_chance`, `freezing_chance`, `shocking_chance`, and `withering_chance`. Movement speed applies only to boots; jump height only to leggings; other allowed armor stats apply to every piece. The old normal weapon whitelist is `attack_speed`, `attack_damage`, `attack_range`, `sweeping_range`, `durability`, `mining_speed`, `undead_damage`, `nether_damage`, `stun_chance`, `flame_chance`, `bleeding_chance`, `shocking_chance`, `poison_chance`, `withering_chance`, `weakening_chance`, `draw_speed`, `freezing_chance`, `leeching_chance`, `fangs`, and `power`. The old bow/crossbow restriction is `power` and `draw_speed` only. These are compatibility policies, not a guarantee every listed ID exists in Runic 26.3.

Runic 26.3 has `bleeding_chance`, `leeching_chance`, `withering_chance`, and `shocking_chance`. Avarice 26.3 currently uses `bleed_chance`, `leech_chance`, `wither_chance`, and `shock_chance`; map these explicitly. `bonus_chance` and `armor_rune_resistance` are not RuneStatType enum entries in the inspected Runic source; they require an approved meaning or a Runic API change. Do not silently omit them. The current 26.3 registry also places `toughness`, `health`, and `resistance` on some weapons, which the old normal weapon whitelist rejects. Decide whether the new design expands compatibility, moves these values elsewhere, or changes the preset, and record the choice in the data. `RuneStatType.byId` must resolve every Runic stat that is applied.

For fixed loadout stats, a safe batching pattern is to build one `RuneStats` value, combine it with existing base stats, then call `RuneStats.set` once. For actual pre-applied rune items on dungeon loot, use `RunicGear.addStats` where compatible and inspect its return value, stacking restrictions, slot checks, and `RuneStacking` updates. It checks for a remaining slot but may receive a template containing multiple stat types; limit loot templates to one enhancement per application or enforce the number of required slots yourself before calling it. After every application, verify the derived used slots and final capacity.

## 7. Armor attributes and Aura

The 1.21.1 base armor split remains head 18%, chest 40%, legs 30%, feet 12%. For total armor 10, the pieces receive 1.8, 4, 3, and 1.2. The new 26.3 `ArmorSetDefinition` has fixed `armor`, `baseResistance`, and `knockbackResistance` values rather than old min/max fields. Use its current values. Add armor as a vanilla `Attributes.ARMOR` modifier on the correct slot group. Add knockback resistance as both a vanilla modifier and a Runic `knockback_resistance` stat in percent units. Add base resistance as a Runic `resistance` stat in percent units. Avoid duplicating native armor: determine whether the set's `armor` is intended to replace the item's prototype armor value or add to it, and implement that choice consistently.

Aura entries do not belong in RuneStats. They are vanilla attribute modifiers on the chest piece only. The old code uses IDs `aura:ability_power`, `aura:ability_force_rampage_bonus`, `aura:ability_lightning_bonus`, `aura:ability_poison_bonus`, `aura:ability_wind_bonus`, `aura:ability_magic_bonus`, `aura:ability_ice_bonus`, `aura:ability_fire_bonus`, `aura:skill_strength_bonus`, `aura:skill_power_bonus`, `aura:skill_agility_bonus`, and `aura:skill_resistance_bonus`. Map Avarice's current shorthand `ability_power`, `rampage`, `lightning`, `poison`, `wind`, `magic`, `ice`, `fire`, `strength`, `power`, `agility`, and `resistance` to real attributes verified in Aura 26.3. Use stable `avarice:loadout_<id>_chest_<attribute>` modifier IDs. Verify each attribute's unit and operation; a percentage and a flat skill bonus may require different operations. Apply Aura after base armor and Runic stat rebuilds, or confirm that subsequent Runic rebuilds preserve it.

## 8. Effects and ordinary enchantments

Runic effects are stored in `DataComponents.ENCHANTMENTS`. Resolve an explicit `Identifier` against the server enchantment registry and require `RuneItem.isEffectEnchantment(holder)` for a Runic effect. Clamp with `RuneItem.clampEffectLevel(holder, requested)`, keep the higher existing level, and check equipment compatibility. Runic's allowlist is datapack and config aware. `RuneItem.createEffectRune` also rejects blacklisted effects. The 26.3 built-in Runic effect list includes `farmersdelight:backstabbing`, `expanded_combat:blocking`, `expanded_combat:ground_slam`, `combat_roll:acrobat`, `combat_roll:longfooted`, `twilightforest:destruction`, `simplyswords:soul_siphoner`, `mysticalagriculture:soul_siphoner`, `aether:renewal`, `simplyswords:catalysis`, `deeperdarker:catalysis`, `dungeons_arise:ensnaring`, and several vanilla effects such as flame, infinity, punch, thorns, and binding_curse. A whitelist entry alone does not make an absent mod enchantment resolvable. Several of these optional mods are not present in the inspected Avarice run/mods directory; validate and handle absence explicitly.

The new Avarice registry stores unqualified names such as `catalysis` and `soul_siphoner`; these are ambiguous and must become fully qualified IDs in resources. Some current ranged pools include `power` and `quick_charge`, which are not in the inspected Runic built-in effect list. Apply these through a separate ordinary enchantment path when valid for the item, rather than claiming they are Runic effects. The old example that places `minecraft:sharpness` in an `EffectSpec` is also not a valid Runic-effect assumption; sharpness requires the ordinary enchantment path or an explicit Runic allowlist extension. Do not reduce existing enchantment levels. Treat unavailable or incompatible required effects as data errors and optional integrations as documented skips.

## 9. Lootbox resource and generator design

Replace or wrap `LootRarityRegistry.randomStack` with a validated weighted entry model that can generate plain items, Runic stat runes, Runic effect runes, and prepared weapons. Use a server datapack resource for each box rarity. The current hardcoded materials should be transcribed as defaults so the crate does not lose existing loot. Do not assume vanilla loot tables drive these crates: `LootCrateBlock` calls the Java registry directly.

Example `data/avarice/runic/lootboxes/rare.json` format to implement:

```json
{
  "version": 1,
  "rarity": "rare",
  "entries": [
    { "type": "item", "id": "minecraft:diamond", "weight": 10, "min_count": 1, "max_count": 3 },
    { "type": "stat_rune", "stat": "bleeding_chance", "weight": 2 },
    { "type": "effect_rune", "enchantment": "minecraft:flame", "weight": 1 },
    {
      "type": "weapon",
      "item": "avarice:iridium_sword",
      "weight": 1,
      "preapplied_runes": { "min": 0, "max": 2, "pool": "avarice:rare_weapon_runes" }
    }
  ]
}
```

The example weights are schema examples, not approved balance. Real shipped weights must be chosen from Avarice's desired loot economy. The generator returns an item and count together; plain materials may be 1–3, while runes and generated weapons are count one. A weighted pool such as `data/avarice/runic/rune_pools/rare_weapon_runes.json` should contain explicit stat/effect rune IDs, weights, and weapon compatibility conditions. Cap selection by remaining slots. Resolve optional item entries only when their mod is loaded. Validate empty pools, negative weights, bad item IDs, unresolved enchants, invalid rune types, and max pre-applied count greater than any possible capacity.

Representative control flow:

```java
LootResult result = lootboxData.roll(rarity, random, level.registryAccess());
ItemStack stack = switch (result.entry()) {
    case PlainItemEntry plain -> plain.create(random);
    case StatRuneEntry rune -> RuneItem.createStatRune(random, rune.type());
    case EffectRuneEntry rune -> RuneItem.createEffectRune(rune.enchantment());
    case WeaponEntry weapon -> dungeonWeapons.create(level, weapon, random);
};
if (stack.isEmpty()) return fallbackLoot();
stack.setCount(result.isUnique() ? 1 : result.count());
```

The exact sealed entry and resource registry types can follow Avarice's existing coding style. The critical behavior is that capacity and runes are rolled once, before the resulting stack is spawned.

## 10. Current 26.3 loadout snapshot

These are the present Java definitions to preserve during data extraction. All numbers are fixed, even though the records expose min/max. Fractions are source units, before Runic percent conversion. `A` is armor total/base resistance/base knockback resistance. `AS`, `P`, and `S` are armor, primary, and secondary stat pools. `AE`, `PE`, and `SE` are armor, primary, and secondary enchantment pools. Unqualified effect names and shorthand stat/Aura names still require resolution as described above.

| Preset | Weapons and utility | A | AS | P | S | AE / PE / SE |
|---|---|---|---|---|---|---|
| Assassin | dagger, dagger; poison bomb | 2 / .04 / .04 | movement_speed .09, attack_speed .05, ability_power .15, rampage 1 | attack_speed .03, bleed_chance .02, poison_chance .02, leech_chance .015 | same as P | none / backstabbing 1 / backstabbing 1 |
| Knight | longsword, dual crossbow; shield | 11 / .22 / .22 | armor_rune_resistance .28, movement_speed .06, health 12, ability_power .15, strength 2 | resistance .05, health 5, attack_damage 4, attack_range .9, toughness 4 | none | none / blocking 1 / infinity 1, quick_charge 3 |
| Berserker | battleaxe, machete; golden bomb | 9 / .16 / .06 | armor_rune_resistance .20, movement_speed .04, health 8, ability_power .15, rampage 1, strength 1 | attack_damage 3, attack_speed .03, health 4, bleed_chance .02, leech_chance .015 | same as P | thorns 1 / destruction 1 / destruction 1 |
| Vanguard | hammer, broadsword; shield | 15 / .44 / .46 | armor_rune_resistance .44, movement_speed .0125, health 32, ability_power .10, lightning 1 | resistance .085, toughness 3.5, health 5, knockback_resistance .08, stun_chance .02 | same as P | thorns 1 / ground_slam 1 / ground_slam 1 |
| Samurai | glaive, dagger; no utility | 10 / .18 / .16 | movement_speed .065, armor_rune_resistance .20, health 12, ability_power .175, poison 1 | attack_range .5, attack_speed .035, sweeping_range .3, attack_damage 1.5 | same as P | acrobat 1, longfooted 1 / none / none |
| Reaper | glaive, dagger; no utility | 10 / .20 / .18 | movement_speed .04, armor_rune_resistance .20, ability_power .55, wind 1 | wither_chance .02, leech_chance .015, fangs 2, undead_damage 3.25, sweeping_range .3 | same as P | none / soul_siphoner 1 / none |
| Ranger | short bow, machete; shield | 7 / .08 / .06 | movement_speed .065, armor_rune_resistance .20, health 6, ability_power .15, power 1, agility 1 | draw_speed .05 | bonus_chance .02, attack_damage 2 | none / flame 1, punch 2, infinity 1, quick_charge 3 / none |
| Marksman | heavy crossbow, longsword; shield | 9 / .12 / .12 | movement_speed .075, armor_rune_resistance .20, health 6, ability_power .35, power 1, resistance 1 | draw_speed .05 | attack_damage 2, bonus_chance .02, attack_range .5 | none / power 2, punch 1, flame 1, infinity 1, quick_charge 3 / none |
| Gladiator | broadsword, dagger; shield | 11 / .20 / .20 | armor_rune_resistance .24, movement_speed .035, health 12, ability_power .35, resistance 1, strength 1 | attack_damage 2, sweeping_range .35, resistance .035, health 3.5, stun_chance .02 | same as P | thorns 1 / blocking 1 / blocking 1 |
| Spellblade | longsword, glaive; no utility | 10 / .18 / .12 | movement_speed .04, ability_power .775, health 6, magic 1, ice 1 | shock_chance .02, fangs 2, bonus_chance .02, attack_damage 2, attack_speed .03 | same as P | none / renewal 1, catalysis 1 / renewal 1, catalysis 1 |
| Warlord | hammer, scatter crossbow; bomb | 14 / .44 / .36 | armor_rune_resistance .44, health 22, movement_speed .06, ability_power .35, fire 1, strength 1 | resistance .085, toughness 3.5, health 5, knockback_resistance .08, stun_chance .02, attack_damage 2.5 | stun_chance .02 | thorns 1 / ground_slam 1, ensnaring 1 / ground_slam 1, ensnaring 1, infinity 1, quick_charge 3, flame 1 |
| Nomad | machete, long bow; shield | 7 / .06 / .06 | movement_speed .10, armor_rune_resistance .10, health 6, ability_power .35, fire 1, poison 1 | attack_speed .035, durability 12 | draw_speed .045 | longfooted 1 / none / none |

The current supplies are Assassin 2 golden apples; Berserker 5 golden apples; Vanguard 5 golden apples; Samurai 2 arcane apples; Reaper 3 arcane apples; Ranger 1 arcane apple; Marksman 2 arcane apples; Gladiator 1 golden apple; Spellblade 4 arcane apples; Warlord 3 golden apples. Knight and Nomad have none. Ranger and Nomad have managed ammunition 30 per wave plus 2 every five levels; Marksman has firework rockets with the same counts. Keep the exact live registry as final authority if this snapshot differs after further user edits.

## 11. Old 1.21.1 preset reference and differences

The supplied old document's twelve examples are useful for intent, but they are not the present 26.3 preset numbers. For instance, old Assassin base resistance/knockback are 1%/1%, while current 26.3 has .04/.04; old Assassin poison chance is 12%, while current 26.3 has .02. Old Knight used one common weapon pool, while current Knight has separate primary and crossbow pools. Old Ranger and Marksman descriptions discuss filtering a shared weapon pool, while the current registry already separates bow and melee pools. The old armor stat lists used namespaced `aura:` IDs, while current 26.3 uses shorthand. The old capacity table was a fixed 5–13 per material, while the requested weapon system now rolls 3–7 for Mana Steel and 20–35 for Prismatic Steel. Preserve current 26.3 values and explicitly resolve all semantic mismatches instead of copying old numbers.

## 12. Resource model and reload behavior

Use one typed, validated server snapshot for loadout definitions, weapon capacity ranges, lootbox pools, and rune pools. A reload parses candidates, resolves required IDs, validates references and weights, then atomically swaps the snapshot. An invalid file retains the previous snapshot and reports the file path and exact field. Existing generated items keep their components when data reloads; new items use the new snapshot. The current `core/reload/AvariceReloads` manages local devtool JSON domains, while Runic registers resource reload listeners for datapacks. For server datapack content, use a proper NeoForge resource reload listener and avoid making the client filesystem reload manager authoritative for gameplay.

Every `LoadoutDefinition` resource should contain namespaced item IDs or stable weapon-kind selectors, armor set values, four armor item references, primary and secondary pools, armor pool, effects, utilities, supplies, ammunition, and optional fallbacks. Validate that all twelve IDs exist, each selected armor piece matches its intended slot, and no preset silently loses a required stat or effect. If some optional mod effect is unavailable, data must state whether to skip it, substitute an explicit fallback, or reject the definition. Menu previews should be built from the same resolved snapshot used by the server grant path.

## 13. Factories and boundaries

Expose a narrow server-side `RunicLoadoutService` or equivalent with separate methods to create prepared loadout weapons, prepared armor, dungeon loot weapons, and standalone runes. The methods return `ItemStack` values and do not place them in inventories. The existing `LoadoutPresetRegistry.grant` handles only placement and player state after calling these factories. `LootCrateBlock` handles only crate opening and spawning; the loot registry chooses entries, and the weapon factory generates completed gear. Shared code owns stat conversion, capacity assignment, compatibility, effect resolution, and slot synchronization so loadouts and loot weapons cannot diverge.

Use an Avarice namespaced generated marker only after a stack has been prepared successfully. Fresh stacks can always be prepared. A retry on a marked stack returns it unchanged or reports a controlled error. A marker must never prevent ordinary player upgrades to the already generated gear. Keep the selected loadout active for its run, as the current `DungeonDeck` design requires.

### Representative stat application code

This is the core conversion and merge, shown with the actual Runic 26.3 class names. The resolved data model must distinguish Runic, Aura, and unsupported entries before this method is called. It must also check item compatibility before applying a stat.

```java
static float runicValue(RuneStatType type, float source) {
    String id = type.id();
    boolean percent = id.contains("chance") || id.contains("resistance")
            || id.contains("speed") || id.contains("range")
            || id.contains("jump") || id.contains("knockback")
            || id.contains("sweeping");
    return percent ? Math.max(1.0F, (float) Math.ceil(source * 100.0F)) : source;
}

static void addFixedBaseStats(ItemStack stack, List<ResolvedStat> specs) {
    RuneStats merged = RuneStats.get(stack);
    for (ResolvedStat spec : specs) {
        if (!spec.allowedOn(stack)) continue;
        float value = runicValue(spec.type(), spec.value());
        merged = RuneStats.combine(merged, RuneStats.single(spec.type(), value));
    }
    RuneStats.set(stack, merged);
    RuneSlots.syncUsedToContents(stack);
}
```

The `ResolvedStat` type above is an Avarice model to define; it is not a Runic class. Reject unknown stat IDs when loading data, before reaching this method. The old code's `Math.max(1, ...)` makes every positive fraction below 1% into at least 1%; decide whether zero means absent before calling it. `RuneStats.combine` is cap aware by default, so verify whether intended fixed preset values exceed Runic's configured caps. `RuneStats.set` rebuilds attributes and glint; inspect the final armor component afterward.

### Representative pre-applied rune code

The loot pool must resolve each candidate to one stat template or one effect. For a stat rune, the template may contain an unresolved negative value that Runic rolls on application. Check the result and the capacity before committing the generated weapon. An effect rune carries an enchantment holder. The following is control flow, with the resolved pool types supplied by Avarice:

```java
static boolean applyGeneratedRune(ItemStack weapon, ResolvedRune rune, RandomSource random) {
    RuneSlots.syncUsedToContents(weapon);
    if (RuneSlots.enabled() && RuneSlots.remaining(weapon) < 1) return false;

    if (rune instanceof ResolvedStatRune stat) {
        if (!stat.allowedOn(weapon)) return false;
        RuneStats applied = RunicGear.addStats(
                weapon, RuneStats.singleUnrolled(stat.type()), random, false);
        return !applied.isEmpty();
    }

    if (rune instanceof ResolvedEffectRune effect) {
        if (!effect.allowedOn(weapon)) return false;
        if (!RuneItem.isEffectEnchantment(effect.enchantment())) return false;
        return RunicGear.addEffect(weapon, effect.enchantment(), effect.level());
    }

    return false;
}
```

`ResolvedRune`, `ResolvedStatRune`, and `ResolvedEffectRune` are Avarice data models to implement. Runic's `RunicGear.addEffect` replaces the level directly, so compare with the existing level before calling it or provide a wrapper that keeps the maximum. Its capacity check is one slot, so enforce one enhancement per selected pool entry. Filter out already present nonstackable stats and incompatible effects to avoid wasted rolls. After a successful application, read `RuneSlots.used`, `RuneSlots.capacity`, and `RuneSlots.countAppliedEnhancements`; reject or reroll inconsistent output rather than storing a forged usage component.

### Representative effect resolution

The enchantment ID is namespaced in data. Resolve it on the server through `Registries.ENCHANTMENT` and the level's registry access. A Runic effect additionally requires `RuneItem.isEffectEnchantment`. Ordinary enchantments take a separate path and do not count as Runic effect slots under `RuneSlots.countAppliedEnhancements`.

```java
Identifier id = Identifier.parse(spec.enchantmentId());
ResourceKey<Enchantment> key = ResourceKey.create(Registries.ENCHANTMENT, id);
Holder.Reference<Enchantment> holder = level.registryAccess()
        .lookupOrThrow(Registries.ENCHANTMENT).get(key).orElse(null);
if (holder == null) {
    // report the source file and id during data resolution
}
```

Confirm the current 26.3 `ResourceKey.create` and registry lookup signatures when compiling. Check item compatibility using the enchantment's 26.3 supported-item rules or Runic's own application path. Use a server registry lookup, never a client cache.

### Grant integration boundary

`LoadoutPresetRegistry.grant` should create all seven prepared gear stacks before mutating player inventory. Resolve the definition by `loadout.loadoutId()` and fail without clearing equipment if it is absent or invalid. Once all preparation succeeds, perform the existing stash/clear/equip logic with the prepared stacks. Keep `DungeonDeck.selectLoadout` and `DungeonRunManager` as selection and run-state coordinators. This avoids a partly granted loadout when one effect or item cannot resolve.

### Resource file inventory

The complete resource set for a data-driven implementation is:

```text
data/avarice/runic/loadouts/assassin.json
data/avarice/runic/loadouts/knight.json
data/avarice/runic/loadouts/berserker.json
data/avarice/runic/loadouts/vanguard.json
data/avarice/runic/loadouts/samurai.json
data/avarice/runic/loadouts/reaper.json
data/avarice/runic/loadouts/ranger.json
data/avarice/runic/loadouts/marksman.json
data/avarice/runic/loadouts/gladiator.json
data/avarice/runic/loadouts/spellblade.json
data/avarice/runic/loadouts/warlord.json
data/avarice/runic/loadouts/nomad.json
data/avarice/runic/weapon_capacity.json
data/avarice/runic/armor_capacity.json
data/avarice/runic/lootboxes/common.json
data/avarice/runic/lootboxes/uncommon.json
data/avarice/runic/lootboxes/rare.json
data/avarice/runic/lootboxes/epic.json
data/avarice/runic/lootboxes/legendary.json
data/avarice/runic/rune_pools/rare_weapon_runes.json
```

The final rune pool file list depends on which lootboxes are configured to produce pre-applied weapons. Include one file for every referenced pool. `armor_capacity.json` must define the chosen armor policy explicitly; the old 5–13 material values are a possible starting point but were not specified for the new random weapon rule. Add any item or material tag files needed to map optional Arsenal variants without string guessing. The sample JSON above defines the shape; loadout JSON must include every field of the current `LoadoutDefinition` and fully qualified effect IDs.

## 14. Verification targets

Compile against the real Runic 26.3 jar and run Avarice's Gradle build. Start a dedicated server with Runic and Aura present. In a game test or live world, select each of the twelve loadouts and inspect the actual components and resulting attributes on all four armor pieces and both weapons. Confirm boots-only movement speed, leggings-only jump height, chest-only Aura, 18/40/30/12 armor shares, fixed stat conversion, effect levels, ranged compatibility, shield placement, supplies, and no duplicate application. Confirm Mana Steel weapon rolls cover 3 through 7 and Prismatic Steel covers 20 through 35, persist after save/load, and never reroll on tooltip or menu opening. Open each lootbox rarity repeatedly, find real Runic runes and pre-enhanced weapons, check count one for unique items, check used slots equal actual enhancements, and check usage never exceeds effective capacity. Verify optional mod absence produces a controlled fallback or data error. Confirm dedicated-server class loading does not touch client-only UI code.

The completed implementation must include the Java integration, bundled data resources, dependency metadata, user-facing tooltip behavior, and precise diagnostics for unsupported data. A document or preview-only change does not complete the feature.
