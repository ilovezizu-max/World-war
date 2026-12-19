# World War — 3D Strategy Prototype

Android strategy-game prototype built with Kotlin and OpenGL ES 2.0.

## Current state

- Full-screen 3D battlefield renderer with low-poly terrain, orbit camera and pinch zoom.
- Strategy simulation core with a generated 128×128 tile map and four nations.
- Twelve unit classes, including infantry, artillery, tanks, aircraft and naval units.
- Core simulation rules for movement, combat, ammunition, fuel, recruitment, construction, research, diplomacy, AI turns, scenarios, save/load and replay recording.
- The 3D renderer now receives live unit snapshots from the simulation and displays units with faction colors.
- The command bar now invokes real recruitment, war declaration, research, save and end-turn actions.
- The status HUD displays the active simulation state.

## Important limitations

The battlefield terrain is still a visual prototype rather than a complete rendering of the 128×128 simulation map. Tap-to-select, movement orders, reachable-tile overlays, attack targeting and combat effects remain to be implemented. The current AI is basic, and two-device Wi-Fi multiplayer is not yet implemented. Save exists in the engine, but a full load interface and automated persistence tests are still needed.

## Open-source research

See [docs/OPEN_SOURCE_RESEARCH.md](docs/OPEN_SOURCE_RESEARCH.md) for the reviewed projects, license notes, architecture decisions and next implementation steps. No third-party source code or game assets were copied in this integration pass.

## Build

The Android project uses Gradle Kotlin DSL. The integration branch is configured to run Kotlin compilation and a debug APK build through GitHub Actions.
