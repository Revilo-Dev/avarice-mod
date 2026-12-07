# room authoring

Room authoring is a development-only proof of the data-driven room pipeline. It is available when `avarice.devtools` is enabled and the player has the game-master permission.

## workflow

1. Use a wooden axe: left-click the first corner and right-click the opposite corner.
2. Place and right-click a room controller, then optionally configure it with `/avarice dev room controller set <id> <type>`.
3. Place and right-click marker blocks. Configure the selected marker with `/avarice dev room marker set <type> <data-id> [connection-id]`.
4. Save with `/avarice dev room save <id> <type>`.
5. Load with `/avarice dev room load <id>`.
6. Generate the fixture floor with `/avarice dev room generate [seed]`.

The valid room types are `hallway`, `corridor`, `room`, `special_room`, `boss_room`, `spawn_room`, and `treasure_room`. Marker types are `connection`, `point_of_interest`, `chest_spawn`, `mob_spawn`, and `substructure_spawn`.

## storage

Saved rooms live under the world save at `config/avarice-dev/rooms`. The editable `<id>.json` file contains versioned metadata, dimensions, local origin, palette, markers, rotations, tags, selection weight, and the name of the compressed `<id>.payload.gz` block payload. The payload is binary and GZIP-compressed so large rooms do not become a single JSON document.

Saves validate before replacing the previous files and use temporary files with atomic moves where the filesystem supports them. IDs are restricted to safe single-path names.

Air is captured as palette data and is skipped during placement. Fluids are captured as their block states. Block entity data is serialized into the payload, but block entity restoration is not implemented in this proof. Entities and scheduled ticks are not captured. Marker blocks and controller blocks are replaced with air; marker metadata is stored separately in room metadata. Missing marker references fail generation rather than silently spawning nothing.

Captures reject unloaded chunks and expose cancellation and progress callbacks. The command currently performs the capture synchronously; large authoring jobs should be run only on bounded development selections until an asynchronous job runner is added.

## fixture floor

The classpath fixtures contain one two-block-high concrete plane for every room category. Hallway and corridor remain separate data categories. The spawn room has a zombie marker and the treasure room has a coin-pile point-of-interest marker. The assembler lays the seven rooms in order, aligns their `floor_one` connection markers, rejects overlapping bounds, and processes the marker definitions server-side.
