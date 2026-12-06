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

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import de.markusbordihn.dailyrewards.Constants;
import de.markusbordihn.dailyrewards.data.rewards.StoredItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.commands.arguments.item.ItemParser;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class ItemStorage {

  public static final int SCHEMA_VERSION = 1;
  public static final String SCHEMA_VERSION_TAG = "SchemaVersion";
  public static final String ITEM_DATA_VERSION_TAG = "ItemDataVersion";
  public static final int MINECRAFT_1_20_1_DATA_VERSION = 3465;

  private static final Logger log = LogManager.getLogger(Constants.LOG_NAME);
  private static final String ID_TAG = "id";
  private static final String COUNT_TAG = "count";
  private static final String COMPONENTS_TAG = "components";
  private static final String INVALID_COMPONENTS_TAG = "InvalidComponents";
  private static final String LEGACY_COUNT_TAG = "Count";
  private static final String LEGACY_TAG_TAG = "tag";
  private static final String LEGACY_INVALID_TAG_TAG = "InvalidTag";
  private static final String REMOVED_COMPONENT_PREFIX =
      String.valueOf(ItemParser.SYNTAX_REMOVED_COMPONENT);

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

  public static Optional<String> convertLegacyNbt(String id, String legacyNbt) {
    CompoundTag legacyItemTag = new CompoundTag();
    legacyItemTag.putString(ID_TAG, id);
    legacyItemTag.putByte(LEGACY_COUNT_TAG, (byte) 1);
    try {
      legacyItemTag.put(LEGACY_TAG_TAG, TagParser.parseTag(legacyNbt));
    } catch (CommandSyntaxException exception) {
      return Optional.empty();
    }
    CompoundTag itemTag = upgrade(legacyItemTag, MINECRAFT_1_20_1_DATA_VERSION);
    return itemTag.contains(COMPONENTS_TAG, Tag.TAG_COMPOUND)
        ? Optional.ofNullable(componentsToText(itemTag.getCompound(COMPONENTS_TAG)))
        : Optional.empty();
  }

  public static String componentsToText(CompoundTag componentsTag) {
    List<String> keys = new ArrayList<>(componentsTag.getAllKeys());
    if (keys.isEmpty()) {
      return null;
    }

    keys.sort(String::compareTo);
    List<String> components = new ArrayList<>();
    for (String key : keys) {
      components.add(
          key.startsWith(REMOVED_COMPONENT_PREFIX) ? key : key + "=" + componentsTag.get(key));
    }
    return ItemParser.SYNTAX_START_COMPONENTS
        + String.join(String.valueOf(ItemParser.SYNTAX_COMPONENT_SEPARATOR), components)
        + ItemParser.SYNTAX_END_COMPONENTS;
  }

  public static CompoundTag textToComponents(String components) throws CommandSyntaxException {
    StringReader reader = new StringReader(components);
    CompoundTag componentsTag = new CompoundTag();
    reader.expect(ItemParser.SYNTAX_START_COMPONENTS);
    reader.skipWhitespace();
    while (reader.canRead() && reader.peek() != ItemParser.SYNTAX_END_COMPONENTS) {
      if (reader.peek() == ItemParser.SYNTAX_REMOVED_COMPONENT) {
        reader.skip();
        componentsTag.put(
            REMOVED_COMPONENT_PREFIX + ResourceLocation.read(reader), new CompoundTag());
      } else {
        String key = ResourceLocation.read(reader).toString();
        reader.skipWhitespace();
        reader.expect(ItemParser.SYNTAX_COMPONENT_ASSIGNMENT);
        reader.skipWhitespace();
        componentsTag.put(key, new TagParser(reader).readValue());
      }
      reader.skipWhitespace();
      if (!reader.canRead() || reader.peek() != ItemParser.SYNTAX_COMPONENT_SEPARATOR) {
        break;
      }

      reader.skip();
      reader.skipWhitespace();
    }
    reader.expect(ItemParser.SYNTAX_END_COMPONENTS);
    if (reader.canRead()) {
      throw TagParser.ERROR_TRAILING_DATA.createWithContext(reader);
    }
    return componentsTag;
  }

  private static DataResult<StoredItem> decode(CompoundTag compoundTag, int storedDataVersion) {
    CompoundTag itemTag = upgrade(compoundTag, storedDataVersion);
    if (isLegacyLayout(itemTag)) {
      itemTag = upgrade(itemTag, MINECRAFT_1_20_1_DATA_VERSION);
    }
    String id = itemTag.getString(ID_TAG);
    if (id.isEmpty()) {
      return DataResult.error(() -> "Stored reward item without id: " + compoundTag);
    }

    if (itemTag.contains(LEGACY_INVALID_TAG_TAG, Tag.TAG_STRING)) {
      log.warn(
          "Stored reward item {} has invalid NBT {}, the item is kept without it.",
          id,
          itemTag.getString(LEGACY_INVALID_TAG_TAG));
    }
    int count = itemTag.contains(COUNT_TAG, Tag.TAG_ANY_NUMERIC) ? itemTag.getInt(COUNT_TAG) : 1;
    String components = null;
    if (itemTag.contains(COMPONENTS_TAG, Tag.TAG_COMPOUND)) {
      components = componentsToText(itemTag.getCompound(COMPONENTS_TAG));
    } else if (itemTag.contains(INVALID_COMPONENTS_TAG, Tag.TAG_STRING)) {
      components = itemTag.getString(INVALID_COMPONENTS_TAG);
    }
    return DataResult.success(new StoredItem(id, Math.max(1, count), components));
  }

  private static CompoundTag encode(StoredItem item) {
    CompoundTag compoundTag = new CompoundTag();
    compoundTag.putString(ID_TAG, item.id());
    compoundTag.putInt(COUNT_TAG, item.count());
    if (item.components() != null) {
      try {
        compoundTag.put(COMPONENTS_TAG, textToComponents(item.components()));
      } catch (CommandSyntaxException exception) {
        compoundTag.putString(INVALID_COMPONENTS_TAG, item.components());
      }
    }
    return compoundTag;
  }

  private static boolean isLegacyLayout(CompoundTag itemTag) {
    return !itemTag.contains(COUNT_TAG)
        && (itemTag.contains(LEGACY_COUNT_TAG) || itemTag.contains(LEGACY_TAG_TAG));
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
