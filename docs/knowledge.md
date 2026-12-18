# Knowledge

Knowledge is personal persistent server state. Dungeon knowledge-book blocks roll from the eligible archive entries. Lore is the largest part of the bundled catalogue. A known fragment becomes a knowledge-point book. Progression manuscripts teach a specified research node directly and never become points.

Room authoring includes a `knowledge_books` loot-spawn category using the existing weight control. At weight 100 it produces only book blocks. The `any` category has a low two-percent companion-book roll per crate, placing the book within three blocks after all crates are placed. Existing knowledge-book POIs migrate to dedicated book loot spawns when read; newly bundled room data uses loot spawns directly.

Return to The Abyss and interact with the Archive Keeper block to claim carried books and books in the stash. The keeper is currently represented by the existing archive bookshelf block. Claims show a toast with the new fragments and points, then open the gospel. Unknown or currently unusable manuscripts remain intact. A claim processes at most 256 books; interact again for larger collections.

The inventory tab beneath Skills opens an inventory-sized nine-slice screen. The gospel hides undiscovered fragments. Its second tab contains a scrollable, draggable research tree with zoom, prerequisite connectors, point costs and a separate Research button. Purchases and prerequisites are checked on the server.

| Branch | Research | Cost |
| --- | --- | ---: |
| Storage | Pouches I / II / III / IV | 1 / 2 / 3 / 4 |
| World | Daylight Generator | 1 |
| Exploration | Hunter's Compass → Dungeon Map | 1 → 2 |
| Greed | Trash Slot → Sacrifices | 1 → 2 |

Pouch research permits the corresponding existing pouch and grants the first one. Daylight research permits the existing generator and grants one. Compass research unlocks a temporary crafting recipe: one compass surrounded by four iron ingots. Its needle tracks the nearest living loaded mob while held. Map research reveals entered rooms and corridors on a top-left minimap, with player position and heading. Discovery is saved for the current run and floor; unexplored rooms are never sent to the client.

Trash research enables the inventory's existing ten-percent sale slot. Sacrifices grants a sacrifice altar, which sells eligible held loot for its full configured value. Protected equipment and knowledge books cannot be sacrificed. The altar currently uses temporary vanilla-texture artwork.

## Editable data

`data/avarice/knowledge/archive.json` is a server datapack resource. Each entry supports `id`, `category`, `title`, `text`, `cost`, `requires`, `reward`, `dungeon_floor`, `branch`, `teaches`, `icon` and `unlock_items`. Categories are lore, weapons, items, secrets, progression and enemy_and_item_info. Research nodes have a branch and a positive cost. Progression entries use `teaches` to reference a research node.

`unlock_items` gates crafting output, relevant item use and configured crate loot for each player. Locked configured crate items fall back to a rusty coin. `reward` grants one item on first unlock. The catalogue reloads with `/reload`; invalid candidates retain the last valid catalogue. Validation rejects duplicate ids or item ownership, missing prerequisites, cycles, malformed identifiers and oversized network data. Existing player unlocks and points persist through reloads and restarts.

The bundled gospel text is explicitly sample content. Later recipes, secrets and additional loot pools are not defined here. Other than the approved compass recipe, this change does not introduce new crafting recipes or loot weights.

## Verification

The final Gradle build passed with 17 unit tests and both required dedicated-server game tests. Automated checks cover duplicate redemption, point costs, prerequisites, direct progression unlocks, persistence codecs, invalid reload rollback, hidden fragments, crafting gates, trash locking and base-only redemption. Copied-world checks verified archive claims and overview toasts, duplicate-to-point conversion, gospel reading, tree scrolling, research purchases, compass recipe discovery and room-by-room minimap discovery. Compass needle targeting, daylight operation and altar sale interaction have not yet received a live UI check.
