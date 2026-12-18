# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Overview

JCFUtils is a Spigot/Bukkit Minecraft server plugin (Spigot API 1.21.4, `api-version: 1.21`) of assorted admin/building utilities plus a labelled-region system. It also serves as a template for other Bukkit plugins (there is a `template` branch with only the `help` command). The Maven project lives in the `JCFUtils/` subdirectory, not the repo root.

## Build

From `JCFUtils/`:

```
mvn            # default goal is "clean install"; produces target/jcfutils-<version>.jar
mvn package
```

- Maven is not on PATH on this machine. IntelliJ's bundled Maven works from the shell, offline, using the cached spigot-api:
  `JAVA_HOME="/c/Program Files/Eclipse Adoptium/jdk-25.0.2.10-hotspot" "/c/Program Files/JetBrains/IntelliJ IDEA Community Edition 2025.2.5/plugins/maven/lib/maven3/bin/mvn" -o -q compile`
  (With `-q`, no output other than JVM warnings means success.)
- There are no tests and no linter. Verify changes by compiling, then dropping the jar into a Spigot server's `plugins/` folder.
- Non-standard layout: `sourceDirectory` is `src/` (no `src/main/java`), and `plugin.yml` sits at the module root and is pulled in as the only resource. `config.yml` is the default config (`saveDefaultConfig()`).
- When bumping the version, update both `pom.xml` and `plugin.yml`.
- The compiler targets Java 21 (`maven.compiler.release` in `pom.xml`), which is what Spigot 1.21.x requires at runtime.
- IntelliJ: the project must be loaded from `JCFUtils/pom.xml` as a Maven project (right-click it → Add as Maven Project). If the IDE only has a plain module at the repo root, `src` is not a source root and `spigot-api` is not on the classpath, so there is no completion or highlighting.

## Architecture

**Commands.** Every command is a subcommand of `/jcfutils` (alias `/jcf`), e.g. `/jcf help`. Commands are public methods on `Plugin` annotated with `@Cmd` (`Command/Cmd.java`) and taking exactly one `CallInfo` parameter. `Command/Registry.register(this)` finds them by reflection in `onEnable`. The method name is the subcommand name unless `name` is given. `argc` is checked exactly, with `-1` meaning varargs; `player = true` rejects console senders; `permission` is optional. Adding a command means adding an annotated method. Nothing needs to change in `plugin.yml`. `CallInfo.getWorld()` falls back to the world named `"world"` when the sender is the console.

**Plugin singleton.** `Plugin.getInstance()` is used everywhere (listeners, `RegionManager`, logging via `Plugin.log`/`Plugin.warn`). It throws if the plugin is not enabled. Cross-component state is held in public static fields on `Plugin`, e.g. `regionPlacingData` (players currently marking region corners) and the spawn counters.

**Special items via lore.** Commands like `dowse`, `mobmover` and `leafblower` give the player an item whose lore marks what it is: the first line is `"Magic Stick"`, `"Mob Mover Stick"` or `"Leafblower"`, and for dowsing the second line is the material name. `listeners/PlayerInteractListener` reads the lore back to decide what the item does. The strings in the command and in the listener must match.

**Regions** (`region/`, design notes in `REGIONS.md`):
- `RegionManager` holds one instance per `World` (`getManager(world)`), with regions in an ID-keyed `TreeMap`. A static per-player "last edited" region backs the `l` shorthand that the `reg*` commands accept in place of an ID.
- `Region` is an AABB (`BoundingBox`) plus id, name and `desc`. The description is not displayed here; other plugins such as GeminiNPC read it. A region can link to a parent (`linkID` is persisted and `link` is rebuilt on load). Links are one level deep: parents cannot themselves be linked. There are two kinds of link:
  - Additive (`reglink`): the child's box becomes part of the parent, making irregular multi-cuboid regions.
  - Subtractive (`regsub`, `isSubtractive`, saved as `subtract`): the child is a hole. It cuts through the parent's own box and through all of the parent's additive children.
- `getRegionSet(loc, ignoreLinks)`: normally returns the top-level parent for any location in it or an additive child, unless the location is in one of that parent's holes. Being in a hole never counts as being in its parent. With `ignoreLinks`, the raw boxes are returned instead (holes included), but holes still exclude the parent and its additive children.
- Every structural change (link, unlink, delete, extend, re-bound, load) must go through `RegionManager.rebuild()`. It rebuilds each region's `subtractive_children` list and then calls `fixVolumes()`. A parent's volume includes its additive children and has its holes removed; the overlap maths is pairwise and only approximate. Volume ordering is what `getRegionList` and `getSmallestRegion` sort by.
- Region creation and rebounding (`regcreate`/`regmod`) store a `RegionPlacingData` for the player. `listeners/BlockDropAndPlaceListener` then catches two place/drop events of that material as the corners and cancels them.
- Persistence: `Region` implements `ConfigurationSerializable` (registered as `"JCFRegion"` in `onEnable`, before loading). Each world is saved to `<dataFolder>/<worldname>_reg.yaml` with string keys. Everything is loaded in `onEnable` and saved in `onDisable`.
- The chunked spatial index described in `REGIONS.md` is not implemented. `getRegionSet` does a linear scan; `rebuild()` is where chunk building would go (it currently just warns "Regions are not chunked!").

**Other components.** `PlayerLog` records join/quit/kick events (wired up through `PlayerJoinListener`), loaded and saved alongside the regions. `CreatureSpawnListener` cancels natural spawns above the configured `lightspawnlevel`.

**Dusk bell.** `onEnable` starts a repeating sync task that calls `Plugin.tick()` every 20 seconds (first run after 60s). `tick()` reads the time of the first loaded world, and once it passes 12000 (dusk) it plays `BLOCK_BELL_USE` to every online player via `playSoundToAll()`, once per tick, five times. The static `eveningChimePhase` tracks this: 0–4 while ringing, -1 when done for the night, and it is reset to 0 whenever the time is below 12000. It starts at -1 so that starting the server at night doesn't ring. Bukkit cancels the task when the plugin is disabled. Any other periodic work can go in `tick()`.
