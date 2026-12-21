# Blindspot

[![Modrinth](https://img.shields.io/modrinth/dt/blindspot?color=00AF5C&label=Modrinth&logo=modrinth)](https://modrinth.com/mod/blindspot)
[![GitHub](https://img.shields.io/badge/GitHub-repo-181717?logo=github)](https://github.com/cheter0410/blindspot)
[![GitHub Release](https://img.shields.io/github/v/release/cheter0410/blindspot)](https://github.com/cheter0410/blindspot/releases)
[![GitHub Issues](https://img.shields.io/github/issues/cheter0410/blindspot)](https://github.com/cheter0410/blindspot/issues)
[![License](https://img.shields.io/github/license/cheter0410/blindspot)](https://github.com/cheter0410/blindspot/blob/main/LICENSE)

A Minecraft Fabric mod aiming to fix small, overlooked client-side performance issues that larger optimization mods don't cover.

## Requirements

- Minecraft 26.4 (26.4, 26.4.1)
- Fabric Loader >= 0.20.1
- Java 25+

Fabric API is not required.

## Features

- **Friends List Optimization:** Caches the friends list instead of rebuilding it on every call.
- **Scoreboard Sidebar Optimization:** Caches the sorted sidebar entries instead of scanning and sorting every score on every frame.
- **Tab List Optimization:** Caches the tab list player order instead of re-sorting all players on every frame while the list is open.
- **Boat Status Optimization:** Caches whether a boat is in water, under water, on land or in the air instead of rescanning the blocks around every boat on every tick.

<details>
<summary><b>Technical Details & Deep Dives</b></summary>

### Friends List presence check overhead

Vanilla's `PlayerSocialManager.getFriends()` converts the whole friends list into a new list through a `Stream` on every call, even though the underlying data only changes when a new friend list arrives. While the friends list is enabled, `PresenceHandler.tick()` calls it once per rendered frame (it is called from `Minecraft.runTick`, not from the 20-per-second game tick). The cost per call is small, but it is repeated work that produces the same result each time.

Blindspot caches the result and only recomputes it when vanilla stores new friend data.

### Scoreboard sidebar rebuilt every frame

To draw the sidebar, vanilla calls `Scoreboard.listPlayerScores()` on every frame. This walks through every score holder the scoreboard knows about, not just the ones on the displayed objective. It then filters out hidden entries, sorts all of them and keeps the top 15. With thousands of entries this scan and sort is paid on every single frame, even when no score has changed. In a test with about 5,000 score entries on the client, the sidebar took about 1.3 ms per frame in vanilla and about 0.04 ms with Blindspot. While scores of the displayed objective changed every tick, it still took about 0.16 ms.

Blindspot keeps the final filtered, sorted and limited list and hands it to vanilla's pipeline in place of the full score list. To know when that list is outdated, Blindspot adds a version counter to every objective that changes whenever one of its scores is created, changed or removed, plus one for the whole scoreboard that changes when all scores of a holder are reset or an objective is removed. The list is only rebuilt when one of these counters changed or a different objective is displayed. Scores of other objectives, such as timers or play time counters that servers update every tick without displaying them, and team changes don't cause a rebuild: the list doesn't depend on them. When it is rebuilt, Blindspot only picks the entries the sidebar shows instead of sorting every score holder, in exactly the order vanilla's sort would give them. Everything after that step still runs every frame exactly as in vanilla: team colors and prefixes, number formats, text widths. Font, language and resource pack changes therefore behave the same as without the mod.

### Tab list re-sorted every frame

While the tab list is open, vanilla sorts all listed players on every frame. Each comparison looks up both players' teams on the scoreboard. The order only depends on the server-provided list order, spectator mode, team and player name, which rarely change.

Blindspot caches the sorted order and lets vanilla rebuild it only when a player is added to or removed from the list, a player's game mode or list order changes, or team membership changes. Ping updates, display names and skins don't affect the order and don't cause a rebuild. The rows themselves (names, ping, scores, hearts) are still drawn by vanilla every frame.

### Boat status rescanned every tick

Every tick, vanilla works out for each boat whether it is in water, under water, on land or in the air. To do so it scans the fluids around the boat and, if it isn't in water, the collision shapes of all blocks below it. This also happens for boats that are parked or moved by the server, and with many boats around it adds up, even though neither the boat nor the blocks near it changed.

Blindspot keeps the last result per boat together with its bounding box and the chunks around it. Every chunk gets a version counter that changes with each block change and whenever the server sends new chunk data. The result is reused only while the bounding box is exactly the same and none of those chunks changed or was unloaded. Otherwise vanilla computes the status as usual. A few blocks, such as pistons, shulker boxes and scaffolding, can change their collision shape without a block change. Vanilla marks these as having a dynamic shape, and results that depend on one are never cached. Only the client world uses the cache, the integrated server in singleplayer is unchanged.

### Turning features off

Every feature can be turned off on its own with the JVM argument `-Dblindspot.disable=<features>`, a comma separated list of `friends`, `sidebar`, `tablist` and `boat`, or `all`. Blindspot then leaves the vanilla code of these features untouched. This helps to find out whether Blindspot is involved in a problem with another mod.

### Verifying the caches

Start the game with the JVM argument `-Dblindspot.verifyCaches=true` to make Blindspot compute the vanilla result alongside every sidebar, tab list and boat status cache hit and compare them. The log then shows any mismatch and, every 1,000 checks, the hit rate. Every check runs the full vanilla computation in addition to the cache, so the game is slower than without Blindspot while it's enabled. It's only meant for testing and bug reports.

</details>

## Installation

1. Download the jar from [Modrinth](https://modrinth.com/mod/blindspot) or the [GitHub Releases page](https://github.com/cheter0410/blindspot/releases)
2. Place it in your `mods` folder.
3. Launch the game normally.

## Compatibility

Blindspot doesn't change what is drawn, what is sent to or received from a server, or how the world is simulated. Its hooks into the sidebar, tab list, scoreboard, boat, chunk and packet handling code only cache results vanilla would compute anyway, or note when those results change.

Tested on Minecraft 26.4.1 together with Sodium, Sodium Extra, Lithium, FerriteCore, ImmediatelyFast, EntityCulling, More Culling, ModernFix, C2ME, ScalableLux, VMP, Krypton and BadOptimizations. None of them covers what Blindspot does, and the cache verification found no differences to vanilla with them installed. It hasn't been tested with every mod.

Mods that completely replace the vanilla sidebar, tab list or boat code may conflict with it. Blindspot is set up so that such a conflict usually shows up as a crash at startup instead of silently wrong results in game. If you run into one, please open an issue with your log.

## Building

Requires JDK 25.

```
./gradlew build
```

The jar is written to `build/libs/`.

The client game tests in `src/gametest` start a headless client, build a big scoreboard sidebar, a full tab list and hundreds of boats, and log how long each of them takes per frame or tick:

```
./gradlew runClientGameTest -PjvmArgs="-Dblindspot.verifyCaches=true"
```

Add `-Dblindspot.disable=all` for the vanilla baseline and `-PwithMods=<folder>` to load other mods from a folder next to Blindspot.

## License

Licensed under LGPL-3.0-only. See [LICENSE](https://github.com/cheter0410/blindspot/blob/main/LICENSE) for details.

## Contributing

Found another small, overlooked performance issue like these? Feel free to open an issue or pull request.
