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

Avarice Blocks contains decorative blocks only. Functional blocks appear in the main Avarice tab; each Avarice tab is sorted alphabetically by item identifier. Each wood panel now uses planks on its top and bottom, with the old standalone plank IDs aliased to the combined panel block and item. Test Crafter is no longer registered; its old block and item IDs resolve to vanilla crafting tables to preserve existing saves. Server checks verify these aliases.
