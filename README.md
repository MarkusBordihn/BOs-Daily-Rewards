# 💰 Daily Rewards (1.20.1)

[![Daily Rewards Versions](http://cf.way2muchnoise.eu/versions/Minecraft_628798_all.svg)](https://www.curseforge.com/minecraft/mc-mods/daily-rewards)

[![Download on CurseForge](http://cf.way2muchnoise.eu/title/628798.svg)](https://www.curseforge.com/minecraft/mc-mods/daily-rewards)
[![Daily Rewards Downloads](http://cf.way2muchnoise.eu/full_628798_downloads.svg)](https://www.curseforge.com/minecraft/mc-mods/daily-rewards)

[![Download on Modrinth](https://img.shields.io/badge/dynamic/json?labelColor=black&color=grey&label=&query=title&url=https://api.modrinth.com/v2/project/IsAmLg1d&style=flat&logo=modrinth)](https://modrinth.com/mod/daily-rewards)
[![Daily Rewards Downloads](https://img.shields.io/badge/dynamic/json?labelColor=black&color=grey&label=&suffix=%20downloads&query=downloads&url=https://api.modrinth.com/v2/project/IsAmLg1d&style=flat&logo=modrinth)](https://modrinth.com/mod/daily-rewards)

[![Report an Issue](https://img.shields.io/badge/dynamic/json?label=Report%20an%20Issue%20%2F%20Bug%20%2F%20Crash%20%2F%20Feature%20Request&labelColor=black&color=grey&query=title&url=https://api.modrinth.com/v2/project/IsAmLg1d&style=flat&logo=github)][issues]

![Calendar](https://raw.githubusercontent.com/wiki/MarkusBordihn/BOs-Daily-Rewards/images/calendar_screen.png)

The Daily Rewards mod rewards your players for playing: monthly reward calendars, login streaks
and advent calendars. It works out of the box and can be adjusted with small JSON files or in game.

⚠️ Version 6.x is a new major version. Configuration and player progress of 5.x are migrated
automatically on the first start, please make a backup of your world and config folder anyway.

## Features

- **Monthly calendar:** One reward per played day, like the classic Daily Rewards.
- **Login streaks:** 7 day (or any length) streaks with milestone rewards.
- **Events:** Advent calendar or any other date range, recurring every year.
- **Welcome package:** Rewards for the first played days, given only once.
- **Rewards:** Items (with NBT), commands, loot tables and experience, several per day.
- **Rarities:** From common to legendary, rarer pools unlock after more played days.
- **Screens:** Calendar, streak path, advent calendar, banner view and the classic 5.x screens.
- **Banners:** Own header images per track, added with a resource pack.
- **Notifications:** Toast and chat messages, "claim all", unclaimed rewards are not lost.
- **Easy setup:** Presets which work without any setup, `/dailyrewards reload`, data packs.
- **In game editing:** Track editor for admins, player access for special rewards, config backups.
- **Inventory button:** Opens the rewards from the inventory, optional key binding.
- **Time zone:** Time zone and reset hour, online time survives relogs, deaths and restarts.
- **Mod loaders:** Fabric, Forge and NeoForge. Vanilla clients can claim via chat on Fabric servers.
- **Languages:** English, German, Japanese, Portuguese, Russian and Chinese.

| Calendar | Streak |
| --- | --- |
| ![Calendar](https://raw.githubusercontent.com/wiki/MarkusBordihn/BOs-Daily-Rewards/images/calendar_screen.png) | ![Streak](https://raw.githubusercontent.com/wiki/MarkusBordihn/BOs-Daily-Rewards/images/streak_screen.png) |

| Advent calendar | Banner |
| --- | --- |
| ![Advent calendar](https://raw.githubusercontent.com/wiki/MarkusBordihn/BOs-Daily-Rewards/images/advent_screen.png) | ![Banner](https://raw.githubusercontent.com/wiki/MarkusBordihn/BOs-Daily-Rewards/images/banner_screen.png) |

| Classic (5.x look) | Track editor |
| --- | --- |
| ![Classic](https://raw.githubusercontent.com/wiki/MarkusBordihn/BOs-Daily-Rewards/images/classic_screen.png) | ![Track editor](https://raw.githubusercontent.com/wiki/MarkusBordihn/BOs-Daily-Rewards/images/track_editor.png) |

## Quick start

1. Install the mod on the server and on the clients.
2. Start the server, the `modern` preset is installed to `config/daily_rewards/tracks/`.
3. Players open their rewards with `/dailyrewards` or the gift button in the inventory.

See the [wiki][wiki] for all options, reward formats, commands and example tracks.

## Development

```
Common/   shared code (all game logic, screens, commands)
Fabric/   Fabric entry points and networking
Forge/    Forge entry points and networking (also published for NeoForge 1.20.1)
NeoForge/ separate module from 1.20.2 on
```

- The reward logic in `Common/.../core` has no Minecraft dependency and is covered by unit tests
  (`./gradlew :Common:test`).
- GameTests run on a Fabric and a Forge server (`./gradlew runAllGameTests`).
- Client tests run in a real game client (`./gradlew allClientTests`).

## AI Assistance

Parts of this project are created with the help of AI tools. Architecture and technical decisions
remain my own, and all final assets are created by hand. See [AI ASSISTANCE](AI_ASSISTANCE.md) for
details.

## License

The code is licensed under MIT, see [LICENSE.md](LICENSE.md). Images, models and other assets are
explicitly excluded.

[issues]: https://github.com/MarkusBordihn/BOs-Daily-Rewards/issues
[wiki]: https://github.com/MarkusBordihn/BOs-Daily-Rewards/wiki
