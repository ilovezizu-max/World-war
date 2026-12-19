# World War — 3D Strategy Prototype

Android strategy-game prototype built with Kotlin and OpenGL ES 2.0.

## Current state

- Full-screen landscape 3D battlefield renderer with low-poly terrain, river, hills, forest, fortified settlement, soldiers and an animated tank.
- Camera orbit with one-finger drag and zoom with a two-finger pinch.
- Strategy simulation core with a generated 128×128 tile map and four nations.
- Twelve unit classes, including infantry, artillery, tanks, aircraft and naval units.
- Core simulation rules for movement, terrain-aware path checks, combat, ammunition, fuel, recruitment, construction, research, diplomacy, AI turns, scenarios, save/load and replay event recording.
- A compact on-screen command bar currently exposes recruitment, war declaration, research, save and end-turn actions.

## Important limitations

The current 3D renderer is still a visual prototype: it does not yet draw every tile, unit and battle event from the 128×128 simulation state. The map interaction, selected-unit command flow, combat animation/effects, complete economy and diplomacy UI, robust AI, and two-device Wi-Fi multiplayer still need integration and testing. The simulation's save method exists, but a full user-facing save/load interface is not complete.

## Build

The Android project uses Gradle Kotlin DSL. The GitHub Actions workflow builds a debug APK; check the Actions tab for the latest run and its APK artifact.
