# Dungeon structure authoring

Enable Avarice development tools with `-Davarice.devtools=true` and use the local world owner or a game master account. Turn on commands in the world settings to use the developer commands. The standard development client already sets the property.

1. Create a world with the **Avarice Structure World** world type. It opens as creative with a grass surface, outlined plots, and floating names over the structure blocks. Start a fresh gallery world if an older preset already generated empty chunks.
2. Open or place a **Dungeon Structure** block. With edit mode off, enter the two absolute corner coordinates as `x y z` and select **Apply Corners**. Select **Enable Axe Edit Mode** to set the first corner with left click and the second with right click. The closest controller in edit mode to the clicked block receives the change. The outline follows its current bounds. Reopen the controller and disable edit mode to use the coordinate fields again.
3. Place **Room Marker** blocks and right click them with an empty hand to edit their type and settings. For door markers, choose a connection ID from the dropdown or choose **New connection ID** to enter one. Use the same ID on doors that can connect. An unconfigured marker prevents saving. Controllers should sit outside the geometry you want to export.
4. Click **Validate**, then **Save** to update the current ID. Use **Save As** with a new ID to create a separate variant. **Load** places a library structure into an empty area at the selection minimum or, without a selection, two blocks east of the controller.
5. **Refresh Library** rescans the files and adds missing plots. **Rebuild Gallery** puts updated or interrupted revisions on fresh plots. Both retain older plots and their edits. Removed files leave their old plots in the world.
6. Use the normal Abyss gateway in a gameplay world to generate a dungeon. Each floor uses the rules in `data/avarice/dungeon_rules/default.json`. Editing the rules requires a datapack reload. The catalogue refreshes with the authoring refresh action or on server restart.

## Preview changes in the dungeon

After the controller reports **Saved**, use these commands from the gallery or the Abyss.

- `/avarice dev dungeon enter` reloads the structure library, builds a preview, and takes you into it.
- `/avarice dev dungeon reset` reloads the library and rebuilds the preview with the same seed. While you are inside, it moves you to the gallery or Abyss during the rebuild and brings you back when the floor is ready.
- `/avarice dev dungeon exit` returns you to the source world. The dungeon exit block does the same during a preview.
- `/avarice dev structure generate <seed>` enters a preview with a chosen seed.

The preview uses saved definitions. Save in-world edits with the controller before testing them. An invalid library edit reports an error before the preview is cleared.

## Structure library

The game or dedicated server directory contains `avarice/structures/<type>/<theme>-<name>-<variant>.room.gz`. Types are `common`, `treasure`, `entry`, `hallway`, `corridor`, `special`, `boss`, `spawn`, and `exit`. The type and complete filename stem form the structure key. Fields use lowercase letters, numbers, underscores and hyphens. Captured files are a single compressed revision with a versioned JSON metadata header and sparse block records. Each save atomically replaces one file.

Bundled or datapack JSON files live under `data/avarice/structures/<type>/`. Local JSON file copies can also live in the writable library. Captured files override local JSON, and both override the datapack definition with the same key. Use `/avarice dev structure export <type> <theme-name-variant>` for a portable JSON copy under `avarice/exports/data/avarice/structures`. Exports require a new output file. Use `/avarice dev structure migrate` to import legacy files from the open world's `config/avarice-dev/rooms` folder. The command keeps the originals and prefixes the imported IDs with `legacy-`. Resolve diagnostics if a legacy marker or block reference is invalid.

## Runtime markers

| Marker | Configuration |
| --- | --- |
| Connection | Outward horizontal facing on the boundary, compatibility ID, odd opening width, and height. The optional reference is a block state used to close unused openings. |
| POI | A registered block state. An exit structure uses an `avarice:dungeon_exit` POI. |
| Chest | Loot table ID and chest facing. |
| Mob | Entity type ID and facing. |
| Substructure | Another structure key such as `common/archive-column-01`. The child aligns its local origin with the marker. Its facing determines its rotation relative to the parent. |

The entry structure's local origin is the player's feet position. Give it two open blocks above a solid floor. Editor placements restore markers without running their effects. Runtime placements use marker metadata and exclude controller and marker blocks.

## Practical bounds

Capture is sparse and walks the selected volume over server ticks. The default capture limit is 32 million scanned positions and four million stored blocks. The scan budget can be changed with `-Davarice.captureVolume=<positions>`. Saved structures are still constrained by Minecraft's world border and build height. Very large structures can fit the gallery while exceeding the existing dungeon floor allocation.

Block states and block entity data are captured. Block states use Minecraft's rotation rules. Arbitrary mod-specific coordinates and directions stored inside block entity data, free entities, and scheduled ticks are outside the format. Air is implicit in captured structures. Place editor copies in empty space. Avoid editing a selection during capture. Cancel a capture or load with `/avarice dev structure cancel`. A cancelled capture leaves the last file intact. Cancelling a load can leave placed blocks in its target area.


## Marker controls

F7 toggles authoring outlines including marker radii and structure bounds. F9 toggles the GUI coordinate inspector; manual UI reload moves to F8. Door markers initialize their facing from the placer and show a blue direction arrow. Mob pools use a dropdown and green radius guides. Intersecting loot-radius contours hide interior segments to show the combined perimeter.

`/avarice dev structure doorways set <floor_id> <block>` saves a closed-doorway block override for a connection group such as `forgotten_archives_1`. It affects closed, unlinked connections on subsequent generation. Linked passages remain open.

The Mini Structure controller uses the same bounds, capture, save and library workflow as Dungeon Structure, with type `mini`. Give mini structures tags to group them. A POI's Mini Structure Selection dropdown offers `structure:any`, `structure:group:<tag>` and `structure:mini/<id>`. The server resolves the selection during generation, honors rotation and origin, and rejects obstructed or out-of-bounds placements. Empty selections are errors. Opening the authoring screen synchronizes mini definitions for the yellow maximum-space outline. Existing direct substructure references remain supported.

The bundled knowledge-book room parses with the current marker constructor. A client already running older Java classes must restart to recognize `knowledge_books`; data reload alone cannot update Java code.
