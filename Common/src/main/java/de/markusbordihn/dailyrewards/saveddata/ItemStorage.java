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

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import de.markusbordihn.dailyrewards.Constants;
import de.markusbordihn.dailyrewards.data.rewards.StoredItem;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class ItemStorage {

  public static final int SCHEMA_VERSION = 1;
  public static final String SCHEMA_VERSION_TAG = "SchemaVersion";
  public static final String ITEM_DATA_VERSION_TAG = "ItemDataVersion";

  private static final Logger log = LogManager.getLogger(Constants.LOG_NAME);
  private static final String ID_TAG = "id";
  private static final String COUNT_TAG = "Count";
  private static final String TAG_TAG = "tag";
  private static final String INVALID_TAG_TAG = "InvalidTag";

  private ItemStorage() {}

  public static int currentDataVersion() {
    return SharedConstants.getCurrentVersion().getDataVersion().getVersion();
  }

  public static int readDataVersionOrCurrent(CompoundTag compoundTag) {
    return compoundTag.contains(ITEM_DATA_VERSION_TAG, Tag.TAG_ANY_NUMERIC)
        ? compoundTag.getInt(ITEM_DATA_VERSION_TAG)
        : currentDataVersion();
  }

  public static boolean needsUpgrade(CompoundTag compoundTag) {
    return readDataVersionOrCurrent(compoundTag) < currentDataVersion();
  }

  public static void writeVersions(CompoundTag compoundTag) {
    compoundTag.putInt(SCHEMA_VERSION_TAG, SCHEMA_VERSION);
    compoundTag.putInt(ITEM_DATA_VERSION_TAG, currentDataVersion());
  }

  public static Codec<StoredItem> codec(int storedDataVersion) {
    return CompoundTag.CODEC.comapFlatMap(
        tag -> decode(tag, storedDataVersion), ItemStorage::encode);
  }

  public static Codec<StoredItem> codecFor(CompoundTag savedDataTag) {
    return codec(readDataVersionOrCurrent(savedDataTag));
  }

  public static Codec<StoredItem> currentCodec() {
    return codec(currentDataVersion());
  }

  private static DataResult<StoredItem> decode(CompoundTag compoundTag, int storedDataVersion) {
    CompoundTag itemTag = upgrade(compoundTag, storedDataVersion);
    String id = itemTag.getString(ID_TAG);
    if (id.isEmpty()) {
      return DataResult.error(() -> "Stored reward item without id: " + compoundTag);
    }

    int count = itemTag.contains(COUNT_TAG, Tag.TAG_ANY_NUMERIC) ? itemTag.getInt(COUNT_TAG) : 1;
    String snbt = null;
    if (itemTag.contains(TAG_TAG, Tag.TAG_COMPOUND)) {
      snbt = itemTag.getCompound(TAG_TAG).toString();
    } else if (itemTag.contains(INVALID_TAG_TAG, Tag.TAG_STRING)) {
      snbt = itemTag.getString(INVALID_TAG_TAG);
    }
    return DataResult.success(new StoredItem(id, Math.max(1, count), snbt));
  }

  private static CompoundTag encode(StoredItem item) {
    CompoundTag compoundTag = new CompoundTag();
    compoundTag.putString(ID_TAG, item.id());
    compoundTag.putInt(COUNT_TAG, item.count());
    if (item.snbt() != null) {
      try {
        compoundTag.put(TAG_TAG, TagParser.parseTag(item.snbt()));
      } catch (CommandSyntaxException exception) {
        compoundTag.putString(INVALID_TAG_TAG, item.snbt());
      }
    }
    return compoundTag;
  }

  private static CompoundTag upgrade(CompoundTag compoundTag, int storedDataVersion) {
    int currentDataVersion = currentDataVersion();
    if (storedDataVersion >= currentDataVersion) {
      return compoundTag;
    }

    try {
      Tag upgraded =
          DataFixers.getDataFixer()
              .update(
                  References.ITEM_STACK,
                  new Dynamic<>(NbtOps.INSTANCE, compoundTag),
                  storedDataVersion,
                  currentDataVersion)
              .getValue();
      if (upgraded instanceof CompoundTag upgradedTag) {
        return upgradedTag;
      }
    } catch (RuntimeException exception) {
      log.error("Unable to upgrade stored reward item {}: {}", compoundTag, exception.getMessage());
    }
    return compoundTag;
  }
}
