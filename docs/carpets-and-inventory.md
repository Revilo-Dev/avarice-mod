# Carpets and inventory

The researched trash slot discards items even when their value is zero. Weapons are rejected. Containers holding weapons are also rejected, so trashing a pouch or bundle cannot bypass the restriction. Eligible contents are discarded with their container; valued items retain the existing ten-percent payout. The full-value sacrifice altar keeps its separate eligibility rules.

During a dungeon run, equipped armor cannot be removed through pickup, shift-click, throwing or hotbar swaps. Replacing it with an item accepted by that armor slot swaps the two stacks atomically. Creative mode retains unrestricted inventory editing. Bulk trash actions skip locked equipped armor.

Four connected carpet blocks are available:

- `avarice:red_carpet`
- `avarice:old_red_carpet`
- `avarice:brown_carpet`
- `avarice:old_brown_carpet`

Only matching carpet blocks connect. A single tile uses the small standalone texture. Single-width runs use the small end and centre textures and rotate for north–south runs. Wider patches use the supplied large edges, corners and centres. Connections update after neighboring blocks are placed or removed. Available centre alternatives use Minecraft's position-seeded model selection, keeping the visual variation stable without storing extra data.

Original assets are preserved. Lowercase aliases resolve the brown uppercase direction filenames and the supplied spelling differences. The connected layout uses the supplied cardinal edge and corner set; no extra diagonal inner-corner artwork has been invented.

`avarice:archive_bookshelf` has seven placement variants and four horizontal facings. Placement selects a shelf variant; `variant=1` through `variant=7` can also be set explicitly with commands. All four sides use the selected shelf artwork, with grimstone bricks on top and bottom. Rotation preserves the chosen variant. The carpets and shelf are exposed in Avarice Blocks and have block drops. East and west carpet texture assignments, including corners, are swapped to match the supplied artwork.

Verification includes server checks for connection updates, all 28 bookshelf states, armor swaps, blocked armor removal, zero-value trash eligibility and weapon protection. All 110 generated model references were checked against their models and local texture files. Full visual inspection has not been performed. The full unit suite encountered the existing room-radius mismatch: its test expects 120 while the committed implementation returns 160; that unrelated behavior was left unchanged.

Avarice Blocks contains decorative blocks only. Functional blocks appear in the main Avarice tab; each Avarice tab is sorted alphabetically by item identifier. Each wood has separate plank and panel blocks. Panels use the dedicated panel top texture on their top and bottom, with panel sides; planks use the plank texture on every face. Four matching wood scraps are available as loot items. Test Crafter is no longer registered; its old block and item IDs resolve to vanilla crafting tables to preserve existing saves. Server checks verify the crafter alias and separate wood registrations.


The dungeon minimap uses the 70 by 70 background and frame textures with a clipped centre. Room geometry uses actual placement bounds rather than cleanup padding, and doorway paths are drawn beneath rooms with a shared interpolated camera transform. Discovered special rooms display the supplied markers. Party cursors use the 5 by 3 player texture with distinct participant colors and interpolated positions.

Newly generated floors persist room types and orthogonal doorway links. Older floor saves remain readable but lack this metadata, so their special markers and connections require a newly generated floor. Discovery data remains compatible with old saves; network protocol 12 requires matching clients and servers. Live visual verification is still required.

Map research follows the minimap in Exploration and costs 3 knowledge points in archive.json. M toggles a HUD-only full discovered map without pausing, capturing movement, or dimming the world. It is rendered at 20 percent opacity (80 percent transparency). The overlay resets on floor changes and is gated by synchronized research.

Old and clean rugs now connect within the same color. Every compatible edge or corner texture participates in a weighted blockstate variant list, rotated from its source orientation into the exposed edge direction.

Loot markers store spawnPercent independently from category weight, defaulting to 25 for old structures. The Loot Chance booster card adds 5 percentage points per copy, capped at 100 percent. Successful patches now contain 3?8 base spawns, with quantity cards scaling the patch and crate output; patch counts cap at 256. Loot Quality cards add to the chance of upgrading crate output rarity by one tier. Existing elite card indices are preserved.

runic/loot_progression.json contains independently editable general quality/quantity and metal/weapon weight curves, plus explicit item material and minimum-floor mappings. Floors 1?7 have weight 1 for Astrite, compared with 35 at floor 8 and 50 at floor 10; later metals stay locked through floor 10. The general item gates prevent high-level nonmetal materials appearing early. A new tier remains locked until its first nonzero curve point. Crate rarity and cards cannot bypass these gates. Weapon kinds are preserved while material is selected from the metal curve; loadout material rules remain separate. Data reload uses GearData last-good snapshot validation.

Mob markers project candidate positions downward to collision surfaces within the room height and check the full entity collision box. Slabs and carpets therefore provide valid fractional-height floors; blocked candidates are skipped rather than using an unsafe centre fallback. The green authoring radius projects to nearby ground and does not clip against carpet or bottom slabs.

Crates require three discrete hits, animate a three-frame synchronized shake, and open immediately for Avarice paxels or c:tools/paxel items. Right-click uses the same hit path. Hit progress is stored in block states. The latest reported entry crash was a missing RoomAssembler$1 enum-switch class, rather than a death-state exception. Marker dispatch now avoids that generated dependency and uses named resumable tasks. Restart the development client after rebuilding; a running JVM cannot safely adopt arbitrary replaced class files. The exact outside-death/reentry scenario and animation appearance still need live-client verification.

Knowledge tree nodes now use the supplied 26 by 26 knowledge textures, native-size textured links, distinct locked/affordable/learned hover states and the special frame for the selected node. Tree hit areas match the new frames.

Debug is operator-only, off by default, and resets when the server stops. Enable with /avarice debug enable; disable with /avarice debug disable or /avarice debug enable false. While enabled, /avarice debug knowledge points shows the balance, points <amount> adds points, learn <id> grants the definition and its prerequisites, learn all grants every definition, and reset clears points and learned knowledge. These commands synchronize the client immediately. Debug grants do not give physical reward items.

The pause menu gains right-side Enter Abyss, Enter Build World, Enter Dungeon and New Dungeon Run buttons for operators while debug is enabled. The buttons execute permission-checked server commands. The build world is a separate structure-gallery dimension and enters creative mode. New Dungeon Run abandons the current run through the normal return path before starting again. Matching protocol 14 clients and servers are required; restart to load the new build-world dimension.

Aura namespace logging is restricted to ERROR and FATAL while debug is off; debug enables DEBUG and higher. This applies after Avarice initialization and does not suppress loader diagnostics from other mods or early startup messages emitted before Avarice initializes. Knowledge command state and logging are server-tested; texture appearance and pause-menu layout still require live client verification.

Latest balance pass reduces rune and weapon selection weights relative to ordinary loot, halves base crate output before existing floor/card multipliers, and reduces loadout armor resistance values by 30 percent. Newly spawned dungeon mobs gain 10 percent melee attack damage. Existing generated equipment and spawned mobs keep their stored values. The full-map fitting area is reduced to 65 percent of the screen dimensions. Crates broadcast vanilla crack stages at hit one and two and clear them on opening; paxels still open them immediately. Every lootbox model now defines a particle texture, and the duplicate per-item particle bursts are removed. Respawn and debug new-run paths clear bound dungeon equipment. Dungeon carpets and torches reject survival left-click breaking regardless of run reentry state. Loading and modifier panels use the Avarice nine-slice background, including labels for elite and loot-chance cards. These visual changes still need live-client verification.

Crates now make a single 10 percent rune roll for the first output only; remaining outputs exclude standalone stat and effect runes. This caps a crate at one standalone rune, with an average near one per ten common crates. This does not remove pre-applied runes on generated weapons. Rune unit values distinguish individual stat templates, effect enchantments, and registered Runic item types.

Common pools now include dirt clumps, wooden clumps, grimstone chunks, moss clumps and stone bricks. Spectral dust and ingots enter rare pools at floor 8 and have rare item rarity. The main creative tab orders functional blocks, utilities, grouped loot (ingots, scraps, clumps/chunks, other loot), then other items; decorative blocks retain their own tab.

New live branching floors reserve the penultimate room for a boss and attach the exit to it. In the absence of authored boss templates, a common-room template is adapted with one boss marker. Authoring offers pool:boss, which chooses from the existing dungeon mob pool and spawns one 1.5 scale mob with triple health and attack damage; projectile damage also triples. Nearby players receive a title and server boss bar. Exit doorways are gated until the boss death is observed; unloading is not treated as victory. Existing generated floors are not retrofitted. Encounter coordination is still in memory like the existing room-combat system; restart recovery and the live gate/title presentation remain unverified.

Validation passed nine targeted tests including eight generated branching seeds, plus both server checks with boss attributes and a 10000-crate rune-rate sample. The older sequential-layout bundled-definition test still fails to find a layout and is not included in this passing targeted run.
