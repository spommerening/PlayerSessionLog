# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Build

```bash
./gradlew clean jar          # Full build → build/libs/PlayerSessionLog-1.0.0.jar
./gradlew compileJava        # Compile only (no JAR)
./gradlew clean              # Wipe build output
```

There are no tests. The only build output that matters is the JAR in `build/libs/`.

## Environment notes

The spec was written for Paper `1.21.2-R0.1-SNAPSHOT` / Java 21, but the actual build environment diverges:

- **Java**: 25 (system default; `1.21.2-R0.1-SNAPSHOT` was never published to Maven)
- **Paper API**: `io.papermc.paper:paper-api:26.1.2.build.67-stable` — Paper's new versioning scheme (`26.1.2` = MC 1.21.2); requires Java 25
- **`api-version` in plugin.yml** remains `'1.21'` as intended

If Paper API needs updating, check latest stable at `https://repo.papermc.io/repository/maven-public/io/papermc/paper/paper-api/maven-metadata.xml` and pick the highest `26.1.2.build.*-stable` version.

## Architecture

The plugin is structured around four responsibilities:

**`SessionLogger`** — the only class that touches the log file for writing. All writes go through `writeLine()`, which holds `synchronized (fileLock)`. Player names pass through `sanitize()` before any write (whitelist regex + control-char strip). Initialize on `onEnable`, close on `onDisable`.

**`SessionHistoryReader`** — reads the log file backwards with `RandomAccessFile` to stay efficient on large files. Scans at most the last 5 MB. Returns lines matching exact token strings (e.g. `"] LOGIN  Notch"`) so player name validation must happen before calling it.

**`PlayerJoinListener`** — owns the `ConcurrentHashMap<UUID, Instant>` of active login times. Both listeners share this map: `PlayerQuitListener` calls `getLoginTime()` / `removeLoginTime()` on the join listener. This cross-listener coupling is intentional and set up via `setJoinListener()` in `onEnable`.

**`PSLCommand`** — handles `/psl reload` and `/psl history <name>`. Tab-complete for `history` only lists online players to avoid leaking offline names.

### Log file format

```
[2026-06-01 09:00:14] LOGIN  Notch
[2026-06-01 09:47:32] LOGOUT Notch (Duration: 00:47:18)
```

LOGIN uses two trailing spaces (`LOGIN  `) and LOGOUT uses one (`LOGOUT `) so both fields are column-aligned. The history reader searches for the full token including those spaces (e.g. `"] LOGIN  " + name`), so the spacing is load-bearing — don't change it without updating `SessionHistoryReader.getLastEntries()`.

### Config keys consumed at runtime

`max-history-entries`, `login-message-delay-ticks`, `log-filename`, `timestamp-format`, `timezone`, `debug`, `history-header`, `history-footer`, `no-history-message` — all read fresh from `getConfig()` each time they are used (except `log-filename` and `timezone`/`timestamp-format`, which are read once during `SessionLogger.initialize()`). `/psl reload` calls `reloadConfig()` which refreshes the in-memory config but does **not** reopen the log file.
