# MurasGuard — Minecraft 26.3 / Fabric

A clean rewrite from scratch. This version intentionally contains only the player compass feature.

## What it does

- Adds a craftable compass named `Компас игроков`.
- Recipe: one vanilla compass surrounded by four diamonds.
- Every second, the compass points to the nearest eligible player in the holder's current dimension.
- Spectators, invisible players, and the holder are excluded.
- If there is no eligible player in the same dimension, the compass target is cleared.
- Server-side only; players do not need a client-side mod install when the server has the required Fabric setup.

## Removed completely

- IP address collection/storage.
- Account counting and account limits.
- Join-time kicks and IP configuration files.

## Build

Target: Minecraft Java 26.3, Fabric Loader 0.19.5, Fabric API 0.170.0+26.3, Java 25, Loom 1.17.21, Gradle 9.6.0.

Run `gradle build`. The mod JAR is written to `build/libs/`.

GitHub Actions is configured at `.github/workflows/build.yml`. Push the project to GitHub or run the workflow manually; download the `MurasGuard-26.3` artifact from the successful Actions run.

## Validation note

The project has been freshly authored for the 26.3 toolchain, but this archive has not yet been compiled or tested in a running Minecraft server. The first GitHub Actions run is the compile check. If it fails, share the complete build log so the exact 26.3 API differences can be corrected.
