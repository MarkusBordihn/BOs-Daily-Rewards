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

import de.markusbordihn.dailyrewards.Constants;
import de.markusbordihn.dailyrewards.saveddata.RewardSavedData;
import de.markusbordihn.dailyrewards.saveddata.TrackSavedData;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class ConfigBackups {

  public static final int MAX_BACKUPS = 10;
  public static final String BACKUPS_FOLDER = "backups";
  public static final String WORLD_FOLDER = "world";
  public static final DateTimeFormatter TIMESTAMP_FORMAT =
      DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

  private static final Logger log = LogManager.getLogger(Constants.LOG_NAME);
  private static final String LOG_PREFIX = "[Backup]";
  private static final int TIMESTAMP_LENGTH = "yyyy-MM-dd_HH-mm-ss".length();

  private ConfigBackups() {}

  public static Path getBackupsDirectory() {
    return DailyRewardsConfig.getConfigDirectory().resolve(BACKUPS_FOLDER);
  }

  public static Optional<Path> create(MinecraftServer server, String reason) {
    HolderLookup.Provider registries = server.registryAccess();
    Map<String, CompoundTag> worldData =
        Map.of(
            RewardSavedData.FILE_ID, savedDataFileTag(RewardSavedData.get(server), registries),
            TrackSavedData.FILE_ID, savedDataFileTag(TrackSavedData.get(server), registries));
    try {
      Path backup =
          create(
              DailyRewardsConfig.getConfigDirectory(),
              getBackupsDirectory(),
              worldData,
              reason,
              LocalDateTime.now());
      prune(getBackupsDirectory(), MAX_BACKUPS);
      log.info("{} Created backup {}", LOG_PREFIX, backup);
      return Optional.of(backup);
    } catch (IOException exception) {
      log.error("{} Unable to create backup ({}): {}", LOG_PREFIX, reason, exception.getMessage());
      return Optional.empty();
    }
  }

  public static Path create(
      Path configDirectory,
      Path backupsDirectory,
      Map<String, CompoundTag> worldData,
      String reason,
      LocalDateTime now)
      throws IOException {
    Path backup = uniqueDirectory(backupsDirectory, TIMESTAMP_FORMAT.format(now) + "_" + reason);
    Files.createDirectories(backup);
    copyIfExists(
        configDirectory.resolve(DailyRewardsConfig.CONFIG_FILE_NAME),
        backup.resolve(DailyRewardsConfig.CONFIG_FILE_NAME));
    copyTree(
        configDirectory.resolve(DailyRewardsConfig.TRACKS_FOLDER),
        backup.resolve(DailyRewardsConfig.TRACKS_FOLDER));
    for (Map.Entry<String, CompoundTag> fileData : worldData.entrySet()) {
      Path worldFile = backup.resolve(WORLD_FOLDER).resolve(fileData.getKey() + ".dat");
      Files.createDirectories(worldFile.getParent());
      NbtIo.writeCompressed(fileData.getValue(), worldFile);
    }
    return backup;
  }

  private static CompoundTag savedDataFileTag(
      SavedData savedData, HolderLookup.Provider registries) {
    CompoundTag fileTag = new CompoundTag();
    fileTag.put("data", savedData.save(new CompoundTag(), registries));
    NbtUtils.addCurrentDataVersion(fileTag);
    return fileTag;
  }

  public static List<Path> list(Path backupsDirectory) throws IOException {
    if (!Files.isDirectory(backupsDirectory)) {
      return List.of();
    }

    try (Stream<Path> entries = Files.list(backupsDirectory)) {
      return entries
          .filter(Files::isDirectory)
          .filter(directory -> isBackupName(directory.getFileName().toString()))
          .sorted(
              Comparator.comparing((Path directory) -> directory.getFileName().toString())
                  .reversed())
          .toList();
    }
  }

  public static int prune(Path backupsDirectory, int keep) throws IOException {
    List<Path> backups = list(backupsDirectory);
    int removed = 0;
    for (Path backup : backups.subList(Math.min(keep, backups.size()), backups.size())) {
      deleteTree(backup);
      removed++;
    }
    return removed;
  }

  private static boolean isBackupName(String name) {
    if (name.length() < TIMESTAMP_LENGTH) {
      return false;
    }

    try {
      LocalDateTime.parse(name.substring(0, TIMESTAMP_LENGTH), TIMESTAMP_FORMAT);
      return true;
    } catch (DateTimeParseException exception) {
      return false;
    }
  }

  private static Path uniqueDirectory(Path parent, String name) {
    Path candidate = parent.resolve(name);
    for (int suffix = 2; Files.exists(candidate); suffix++) {
      candidate = parent.resolve(name + "_" + suffix);
    }
    return candidate;
  }

  private static void copyIfExists(Path source, Path target) throws IOException {
    if (!Files.isRegularFile(source)) {
      return;
    }

    Files.createDirectories(target.getParent());
    Files.copy(source, target, StandardCopyOption.COPY_ATTRIBUTES);
  }

  private static void copyTree(Path source, Path target) throws IOException {
    if (!Files.isDirectory(source)) {
      return;
    }

    try (Stream<Path> paths = Files.walk(source)) {
      for (Path path : paths.toList()) {
        Path destination = target.resolve(source.relativize(path).toString());
        if (Files.isDirectory(path)) {
          Files.createDirectories(destination);
        } else {
          Files.copy(path, destination, StandardCopyOption.COPY_ATTRIBUTES);
        }
      }
    }
  }

  private static void deleteTree(Path root) throws IOException {
    try (Stream<Path> paths = Files.walk(root)) {
      for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
        Files.delete(path);
      }
    }
  }
}
