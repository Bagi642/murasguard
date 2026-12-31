# MurasGuard — Compass Only (Minecraft Java 26.3 / Fabric)

A server-side player locator compass mod. This project is a clean implementation and does not collect IP addresses, count accounts, or kick players based on IP.

## Features

- Custom item: **Компас игроков**.
- Default target refresh interval: **30 minutes** (18,000 ticks).
- The compass points to the nearest eligible player in the holder's current dimension.
- Spectators, invisible players, and players excluded by an administrator are not valid targets.
- Target positions are refreshed on server startup and then at the configured interval.
- The interval and excluded-player list persist in `config/murasguard.properties`.
- Recipe is unlocked in the recipe book after the player has obtained a compass, nether star, diamond, and redstone.

## Crafting recipe

```text
[   ] [Nether Star] [   ]
[Diamond] [Compass] [Diamond]
[   ] [Redstone] [   ]
```

## Admin commands

All commands require operator permission level 2 or higher.

- `/murasguard exclude <player>` — exclude an online player from being selected by compasses.
- `/murasguard include <player>` — allow that player to be selected again.
- `/murasguard interval <minutes>` — change the refresh interval (1–10080 minutes).
- `/murasguard status` — show the current interval and number of excluded players.

The exclude/include commands identify players by UUID, so the setting remains attached to the same account if their username changes. The target must be online when the command is used.

## Build

Target toolchain in `gradle.properties`: Minecraft 26.3, Fabric Loader 0.19.5, Fabric API 0.170.0+26.3, Java 25, Loom 1.17.21, Gradle 9.6.0.

Run `gradle build`. The JAR is written to `build/libs/`. GitHub Actions is configured in `.github/workflows/build.yml`; upload the project to the existing repository and run the workflow.

## Validation

The source and data files have been updated to the requested behavior. They still need a successful GitHub Actions compile and an in-game server test against the exact 26.3 Fabric toolchain before the JAR should be considered verified.
