/*
 * Copyright 2026 Markus Bordihn
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy of this software and
 * associated documentation files (the "Software"), to deal in the Software without restriction,
 * including without limitation the rights to use, copy, modify, merge, publish, distribute,
 * sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all copies or
 * substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT
 * NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM,
 * DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */

package de.markusbordihn.dailyrewards.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigBackupsTest {

  private static final LocalDateTime NOW = LocalDateTime.of(2026, 9, 28, 14, 30, 5);

  @TempDir Path root;

  private Path configDirectory() throws IOException {
    Path configDirectory = this.root.resolve("config");
    Files.createDirectories(configDirectory.resolve("tracks/nested"));
    Files.writeString(
        configDirectory.resolve(DailyRewardsConfig.CONFIG_FILE_NAME), "preset=modern");
    Files.writeString(configDirectory.resolve("tracks/monthly.json"), "{}");
    Files.writeString(configDirectory.resolve("tracks/nested/event.json"), "{}");
    return configDirectory;
  }

  private Path backupsDirectory() {
    return this.root.resolve("config").resolve(ConfigBackups.BACKUPS_FOLDER);
  }

  private List<String> names(List<Path> backups) {
    return backups.stream().map(backup -> backup.getFileName().toString()).toList();
  }

  @Test
  void copiesConfigTracksAndWritesWorldData() throws IOException {
    CompoundTag playersTag = new CompoundTag();
    playersTag.putString("player", "data");

    Path backup =
        ConfigBackups.create(
            this.configDirectory(),
            this.backupsDirectory(),
            Map.of("daily_rewards_players", playersTag),
            "manual",
            NOW);

    assertEquals("2026-09-28_14-30-05_manual", backup.getFileName().toString());
    assertEquals(
        "preset=modern", Files.readString(backup.resolve(DailyRewardsConfig.CONFIG_FILE_NAME)));
    assertTrue(Files.isRegularFile(backup.resolve("tracks/monthly.json")));
    assertTrue(Files.isRegularFile(backup.resolve("tracks/nested/event.json")));
    assertEquals(
        playersTag,
        NbtIo.readCompressed(
            backup.resolve("world/daily_rewards_players.dat"), NbtAccounter.unlimitedHeap()));
    assertFalse(Files.exists(backup.resolve("world/daily_rewards_tracks.dat")));
    assertFalse(Files.exists(backup.resolve(ConfigBackups.BACKUPS_FOLDER)));
  }

  @Test
  void addsSuffixWhenNameIsTaken() throws IOException {
    Path configDirectory = this.configDirectory();
    Path first =
        ConfigBackups.create(configDirectory, this.backupsDirectory(), Map.of(), "manual", NOW);
    Path second =
        ConfigBackups.create(configDirectory, this.backupsDirectory(), Map.of(), "manual", NOW);

    assertEquals("2026-09-28_14-30-05_manual", first.getFileName().toString());
    assertEquals("2026-09-28_14-30-05_manual_2", second.getFileName().toString());
    assertEquals(
        List.of("2026-09-28_14-30-05_manual_2", "2026-09-28_14-30-05_manual"),
        this.names(ConfigBackups.list(this.backupsDirectory())));
  }

  @Test
  void listsNewestFirstAndIgnoresForeignFolders() throws IOException {
    Path configDirectory = this.configDirectory();
    ConfigBackups.create(
        configDirectory, this.backupsDirectory(), Map.of(), "old", NOW.minusDays(1));
    ConfigBackups.create(configDirectory, this.backupsDirectory(), Map.of(), "new", NOW);
    Files.createDirectories(this.backupsDirectory().resolve("keep_me"));

    assertEquals(
        List.of("2026-09-28_14-30-05_new", "2026-09-27_14-30-05_old"),
        this.names(ConfigBackups.list(this.backupsDirectory())));
    assertEquals(List.of(), ConfigBackups.list(this.root.resolve("missing")));
  }

  @Test
  void prunesToTheNewestBackups() throws IOException {
    Path configDirectory = this.configDirectory();
    for (int day = 0; day < 12; day++) {
      ConfigBackups.create(
          configDirectory, this.backupsDirectory(), Map.of(), "manual", NOW.plusDays(day));
    }
    Files.createDirectories(this.backupsDirectory().resolve("keep_me"));

    assertEquals(2, ConfigBackups.prune(this.backupsDirectory(), ConfigBackups.MAX_BACKUPS));

    List<String> remaining = this.names(ConfigBackups.list(this.backupsDirectory()));
    assertEquals(ConfigBackups.MAX_BACKUPS, remaining.size());
    assertEquals("2026-10-09_14-30-05_manual", remaining.get(0));
    assertEquals("2026-09-30_14-30-05_manual", remaining.get(remaining.size() - 1));
    assertTrue(Files.isDirectory(this.backupsDirectory().resolve("keep_me")));
  }
}
