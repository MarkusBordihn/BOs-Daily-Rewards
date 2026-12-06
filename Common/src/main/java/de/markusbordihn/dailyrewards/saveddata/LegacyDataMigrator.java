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

package de.markusbordihn.dailyrewards.saveddata;

import com.mojang.serialization.Codec;
import de.markusbordihn.dailyrewards.Constants;
import de.markusbordihn.dailyrewards.core.LegacyConfigMigrator;
import de.markusbordihn.dailyrewards.data.rewards.RewardEntry;
import de.markusbordihn.dailyrewards.data.rewards.PendingReward;
import de.markusbordihn.dailyrewards.data.rewards.StoredItem;
import de.markusbordihn.dailyrewards.data.track.TrackState;
import de.markusbordihn.dailyrewards.rewards.RewardItems;
import de.markusbordihn.dailyrewards.rewards.RewardManager;
import java.io.File;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class LegacyDataMigrator {

  private static final Logger log = LogManager.getLogger(Constants.LOG_NAME);
  private static final String LOG_PREFIX = "[Migration]";

  private LegacyDataMigrator() {}

  public static void migrateIfNeeded(MinecraftServer server, RewardSavedData data) {
    if (data.isLegacyMigrated()) {
      return;
    }

    int migrated = migrate(server.getWorldPath(LevelResource.ROOT).resolve("data"), data);
    if (migrated > 0) {
      log.info(
          "{} Imported Daily Rewards 5.x progress of {} player track(s).", LOG_PREFIX, migrated);
    }
    data.setLegacyMigrated(true);
  }

  public static int migrate(Path dataFolder, RewardSavedData data) {
    return migrateFile(
            dataFolder.resolve(Constants.MOD_ID + "_user.dat").toFile(),
            "UserRewards",
            LegacyConfigMigrator.DEFAULT_TRACK_ID,
            data)
        + migrateFile(
            dataFolder.resolve(Constants.MOD_ID + "_user_special.dat").toFile(),
            "SpecialUserRewards",
            LegacyConfigMigrator.SPECIAL_TRACK_ID,
            data);
  }

  private static int migrateFile(File file, String listTag, String trackId, RewardSavedData data) {
    if (!file.exists()) {
      return 0;
    }

    log.warn(
        "{} Found deprecated Daily Rewards 5.x player data {}, the import of 5.x data will be"
            + " removed in a future version.",
        LOG_PREFIX,
        file);

    int migrated = 0;
    YearMonth currentMonth = YearMonth.from(RewardManager.today());
    String currentKeyPrefix = currentMonth.getYear() + "-" + currentMonth.getMonthValue() + ":";
    try {
      CompoundTag root = NbtIo.readCompressed(file.toPath(), NbtAccounter.unlimitedHeap());
      Codec<StoredItem> itemCodec =
          ItemStorage.codec(
              NbtUtils.getDataVersion(root, ItemStorage.MINECRAFT_1_20_1_DATA_VERSION));
      CompoundTag compoundTag =
          root.contains("data", Tag.TAG_COMPOUND) ? root.getCompound("data") : root;
      ListTag entries = compoundTag.getList(listTag, Tag.TAG_COMPOUND);
      for (int index = 0; index < entries.size(); index++) {
        CompoundTag entry = entries.getCompound(index);
        String key = entry.getString("YearMonthUser");
        if (!key.startsWith(currentKeyPrefix)) {
          continue;
        }

        UUID uuid;
        try {
          uuid = UUID.fromString(key.substring(currentKeyPrefix.length()));
        } catch (IllegalArgumentException exception) {
          continue;
        }
        if (data.profile(uuid).tracks().containsKey(trackId)) {
          continue;
        }

        TrackState state = migrateEntry(entry, currentMonth.toString(), itemCodec);
        data.updateTrack(uuid, trackId, current -> state);
        migrated++;
      }
    } catch (Exception exception) {
      log.error("{} Unable to import {}: {}", LOG_PREFIX, file, exception.getMessage());
    }
    return migrated;
  }

  private static TrackState migrateEntry(
      CompoundTag entry, String periodKey, Codec<StoredItem> itemCodec) {
    int rewardedDays = entry.getInt("RewardedDays");
    String lastRewardDate = normalizeDate(entry.getString("LastRewardedDay"));
    List<PendingReward> pending = new ArrayList<>();
    ListTag items = entry.getList("RewardItems", Tag.TAG_COMPOUND);
    for (int day = 0; day < items.size(); day++) {
      Optional<RewardEntry> rewardEntry = importItem(items.getCompound(day), itemCodec);
      if (rewardEntry.isPresent()) {
        pending.add(new PendingReward(periodKey, day, List.of(rewardEntry.get())));
      }
    }
    return new TrackState(
        periodKey,
        lastRewardDate,
        lastRewardDate.isEmpty() ? 0 : 1,
        0,
        rewardedDays,
        0,
        IntStream.range(0, rewardedDays).boxed().toList(),
        pending);
  }

  public static Optional<RewardEntry> importItem(
      CompoundTag itemTag, Codec<StoredItem> itemCodec) {
    return itemCodec
        .parse(NbtOps.INSTANCE, itemTag)
        .result()
        .filter(storedItem -> RewardItems.getItem(storedItem.id()).isPresent())
        .map(
            storedItem ->
                RewardEntry.item(storedItem.id(), storedItem.count(), storedItem.components()));
  }

  static String normalizeDate(String legacyDate) {
    if (legacyDate == null || legacyDate.isBlank()) {
      return "";
    }

    String[] parts = legacyDate.trim().split("-");
    try {
      return LocalDate.of(
              Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2]))
          .toString();
    } catch (RuntimeException exception) {
      return "";
    }
  }
}
