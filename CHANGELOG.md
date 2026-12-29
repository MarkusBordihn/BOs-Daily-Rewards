# Changelog for Daily Rewards (26.4)

## Note

This change log includes the summarized changes. For the full changelog, please go to
the [GitHub History][history] instead.

### 6.1.1

- Fixed "Available in" showing one day too many per missed day on calendar and event tracks.
- Fixed the banner, streak and classic screens not opening at today's reward after missed days.
- Fixed "Event over" showing after the last claim although the event still runs that day.
- Added `dateFormat` to show dates as "7. November", "November 7" or "2026-11-07".

### 6.1.0

- Fixed "from earlier" listing clicked milestones and unclaimed rewards of other tracks.
- Fixed tracks after the seventh having no tab and long titles overlapping other text.
- Fixed `/dailyrewards reward list` showing milestones one day too late.
- Fixed the `daily_rewards.cfg` header, edited track files need `/dailyrewards import <id>`.
- Fixed tracks staying locked after turning the debug time back.
- Changed the progress text to "0 of 7 days" and a broken streak to "restarted".
- Changed finished `once` tracks to stay open until the next day instead of switching the tab.
- Changed the screen style "Advent calendar" to "Door calendar" without snow, the id stays `advent`. Add `"theme": "christmas"` to existing `advent` tracks to keep the snow.
- Changed the classic screen textures, resource packs for it need an update.
- Changed `claim` and `open` to show for all players, `allowPlayerCommand=false` refuses them.
- Removed `lock_day`, existing entries are read as `skip_day`.
- Added track themes, resource packs can give each track its own background.
- Added `new_players_only` for tracks that only first-time players get.
- Added `"shuffle_doors": false` to keep the calendar doors in day order.
- Added the placeholders `%track%`, `%streak%` and `%total%` for command rewards.
- Added 10 event banners and the door themes `halloween` and `launch_week`.
- Added `/dailyrewards debug ready` and `debug toast` to test days, toasts and chat hints.
- Improved the door calendar with a banner, centred doors and open and claim animations.
- Improved the tabs, inactive tabs are darker.

### 6.0.0

⚠️ Complete rewrite for Fabric, Forge and NeoForge 26.4. Configs and player progress of 5.x
are migrated automatically (see "Updating from 5.x" in the wiki), please make a backup anyway.

- Fixed #16, #18, #43 and #44 by reporting invalid config values instead of replacing them.
- Fixed #4, #7 and #28 by removing the reward slots, rewards are claimed with a click.
- Fixed #5 by handling empty and invalid fill item lists, loot bags no longer use rare items.
- Fixed #27 and #50 by separating client and server code and identifying players by UUID.
- Fixed #34 and #49 by adding `classicView` to choose the view of the classic screen.
- Fixed #40 by storing the online time in the world, it no longer resets on death or travel.
- Fixed rewards leaking between worlds, lost unknown items and broken tracks stopping the server.
- Changed the configuration to `daily_rewards.cfg` and one JSON file per reward track.
- Changed the reward day to use a configurable time zone and reset hour.
- Changed unclaimed rewards to stay claimable after the month (`keepUnclaimedRewards`).
- Changed the order of this month's open rewards, it is generated again after the update.
- Changed item NBT in reward tracks to the `[components]` syntax, old NBT is converted and reported.
- Removed `/DailyRewards` (use `/dailyrewards`) and the 5.x marker items, leftovers turn into air.
- Added reward tracks (`monthly`, `weekly`, `streak`, `once`, `event`) in config and data packs.
- Added missed day handling per track and streak milestones beyond 31 days (#19, #33).
- Added commands, loot tables, XP, NBT items, several rewards per day and rarity pools (#17, #35).
- Added the presets `modern`, `classic` and `server` with welcome package and Christmas tracks.
- Added calendar, streak, advent calendar, banner and classic screens to choose from (#24).
- Added hidden rewards, advent doors and tracks with `preview` off reveal nothing in advance.
- Added toasts, a "Claim all" button and one combined chat message for granted rewards.
- Added an inventory button, a key binding (#30) and an in game track editor (#31).
- Added `/dailyrewards access` (#26, #38) and `show` for command blocks and NPCs (#6, #29).
- Added commands to manage tracks and backups and to test tracks without waiting.
- Added join hints with the time left (`joinReminder`) and a chat fallback for vanilla clients.
- Added Japanese and completed Portuguese, Russian and Chinese translations (#41, #47, #51).
  They are machine translated, corrections are welcome.

[history]: https://github.com/MarkusBordihn/BOs-Daily-Rewards/commits/
