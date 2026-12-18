# Display Entity Manipulation

[![Build](https://github.com/Zaneriis/DisplayEntityManipulation/actions/workflows/build.yml/badge.svg)](https://github.com/Zaneriis/DisplayEntityManipulation/actions/workflows/build.yml)

A **client-side Fabric mod for Minecraft 26.3** to edit display entities (text, block and item displays) in the world, in the spirit of Axiom's display tools but without anything else. No server mod required.

## Features
- Select any display entity with an accurate oriented-box raycast (billboard and transformation included).
- Move / rotate / scale gizmo with axis and plane handles; hold `Alt` to snap (1/16 block, 15°).
- Properties panel: position, rotation, billboard, brightness, glow, shadow, interpolation, full transformation, text (`&` codes or SNBT/JSON components), block state and item (including the held item with its components).
- Create, duplicate and delete display entities, with undo/redo.

## Controls (rebindable)
| Key | Action |
|---|---|
| `G` | Toggle the editor |
| Left click | Select / drag a gizmo handle |
| Right click or `I` | Properties panel |
| `R` | Cycle tool |
| `N` | Create a display entity where you aim |
| `Ctrl+D` / `Delete` | Duplicate / delete |
| `Ctrl+Z` / `Ctrl+Y` | Undo / redo |

## How it works
Changes are sent with vanilla commands (`/data merge entity`, `/summon`, `/kill`), so you need permission to run them (operator, or singleplayer with cheats). Nothing else is installed on the server.

## Requirements
Minecraft 26.3, Fabric Loader ≥ 0.20.1, Fabric API, Java 25.

## Building
`./gradlew build` → `build/libs/`. See [CONTRIBUTING.md](CONTRIBUTING.md). Released under the [MIT license](LICENSE).
