# Open-source research and integration notes

## Integration branch

This work is isolated on `integration/open-source-systems`. The existing `main` and `rebuild/3d-strategy-core` branches have not been overwritten.

## External projects reviewed

### Rusted Warfare eXtension (RWX)
- Repository: https://github.com/yomi2539/RWX
- Relevant ideas: Android RTS architecture, peer-to-peer multiplayer, real-time unit control and extensible game modes.
- License: GNU AGPL-3.0.
- The repository README also states that assets belong to their original authors and describes the project as an unofficial extension for educational/research purposes with commercial-use restrictions.
- Decision: do not copy code or assets into World War. Use only high-level architectural inspiration unless a separate license review establishes a compatible route.

### Unciv
- Repository: https://github.com/yairm210/Unciv
- Relevant ideas: turn-based strategy systems, technology trees, diplomacy, economy, AI decision structure and data-driven game definitions.
- License: Mozilla Public License 2.0.
- Decision: use design patterns and independently implement the systems in the existing Kotlin/OpenGL architecture. Any future direct source reuse requires preserving MPL notices and satisfying its file-level source obligations.

### HexWar
- Repository: https://github.com/Qxx12/Canister.HexWar
- Relevant ideas: weighted movement/pathfinding, map interaction, order queues, turn resolution, layered AI and 2D/3D interaction design.
- Stack: TypeScript, React and Three.js; not directly portable to this Android Kotlin/OpenGL project.
- A LICENSE file was not found at the repository root during this review.
- Decision: inspiration only; do not copy code until the project license is identified.

## World War architecture findings

The repository currently contains two separate game-rule implementations:
1. `com.kingdomwars.ultimate.GameEngine`: the runtime engine used by the original activity; square 128x128 map, four factions, 12 unit classes, resources, research, diplomacy, save/load, combat and basic AI.
2. `com.kingdomwars.ultimate.game.GameEngine`: a separate hex-grid/action-based model with weighted movement, combat reports, typed resources and scenario state. It is not connected to the current activity or renderer.

The first engine remains the active runtime for this integration pass because it is already used by the Android screen and contains the existing campaign state. The second architecture should not be merged blindly; its stronger concepts (weighted pathfinding, explicit actions/results and typed definitions) should be migrated selectively after tests are added.

## Implemented on this branch

- Added an engine-to-renderer snapshot bridge. Unit state is copied under the engine monitor and delivered to the OpenGL thread with `queueEvent`.
- The 3D view now renders units from the live simulation instead of relying only on the demonstration tank and infantry.
- Units are colored by faction and use different simple silhouettes for heavy and airborne classes.
- The camera initially focuses on the first faction's capital area so its starting units are in view.
- The Infantry, Tank, Declare War, Research, Save and End Turn buttons now invoke actual engine methods.
- The status display now reads the active turn, faction and unit/territory counts from the engine.

## Known limitations still open

- The map is not yet rendered tile-by-tile from the simulation; the terrain remains a presentation prototype.
- There is not yet tap-to-select, reachable-tile highlighting, move orders or attack targeting in the 3D view.
- The current movement algorithm in the square-grid engine uses Manhattan distance and treats all traversable terrain equally. The alternate hex engine has weighted movement, but its rules and coordinate system cannot be transplanted directly.
- The AI is basic and needs path-aware planning, threat evaluation and deterministic turn tests.
- Local Wi-Fi multiplayer is not implemented.
- Save/load needs a user-facing load action and validation tests.
- The build workflow is configured to run on this integration branch; its result must be checked before merging.

## Next implementation order

1. Confirm Kotlin compilation and debug APK build.
2. Add tests for movement, combat, recruitment, turn progression and save/load.
3. Render a camera-visible subset of the actual 128x128 terrain efficiently (batched geometry; avoid one draw call per tile).
4. Add screen-to-ground picking, unit selection and movement-range overlays using the exact renderer camera matrices.
5. Connect move and attack orders to the existing engine with clear action feedback.
6. Replace the basic AI with path-aware, testable decision logic.
7. Design and test local Wi-Fi synchronization only after deterministic game-state serialization is stable.

No third-party source code or game assets have been copied in this integration pass.
