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

package de.markusbordihn.dailyrewards.data.rewards;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.markusbordihn.dailyrewards.core.storage.LenientCodecs;
import de.markusbordihn.dailyrewards.core.storage.RewardSyntax;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public record RewardEntry(
    RewardType type,
    String id,
    int count,
    String components,
    List<String> commands,
    String icon,
    String name,
    RewardRarity rarity) {

  public static final RewardEntry EMPTY =
      new RewardEntry(RewardType.EMPTY, "", 0, null, List.of(), null, null, RewardRarity.COMMON);
  public static final Codec<RewardEntry> FILE_CODEC =
      LenientCodecs.json(RewardSyntax::parseEntry, RewardSyntax::entryToJson);
  public static final String MOD_NAMESPACE = "daily_rewards:";
  private static final String MINECRAFT_NAMESPACE = "minecraft:";

  public RewardEntry {
    id = id == null ? "" : id;
    components = components == null || components.isBlank() ? null : components;
    commands = commands == null ? List.of() : List.copyOf(commands);
    icon = icon == null || icon.isBlank() ? null : normalizeId(icon);
    name = name == null || name.isBlank() ? null : name;
    rarity = rarity == null ? RewardRarity.COMMON : rarity;
  }

  public static RewardEntry item(String id, int count) {
    return item(id, count, null);
  }

  public static RewardEntry item(String id, int count, String components) {
    return new RewardEntry(
        RewardType.ITEM,
        normalizeId(id),
        Math.max(1, count),
        components,
        List.of(),
        null,
        null,
        RewardRarity.COMMON);
  }

  public static RewardEntry xp(int amount) {
    return new RewardEntry(
        RewardType.XP, "", Math.max(1, amount), null, List.of(), null, null, null);
  }

  public static RewardEntry special(RewardType type) {
    return new RewardEntry(type, "", 0, null, List.of(), null, null, RewardRarity.COMMON);
  }

  public static Codec<RewardEntry> codec(Codec<StoredItem> itemCodec) {
    Codec<EntryData> dataCodec =
        RecordCodecBuilder.create(
            instance ->
                instance
                    .group(
                        Codec.STRING.fieldOf("Type").forGetter(EntryData::type),
                        itemCodec.optionalFieldOf("Item").forGetter(EntryData::item),
                        Codec.INT.optionalFieldOf("Amount").forGetter(EntryData::amount),
                        Codec.STRING.optionalFieldOf("LootTable").forGetter(EntryData::lootTable),
                        Codec.STRING
                            .listOf()
                            .optionalFieldOf("Commands", List.of())
                            .forGetter(EntryData::commands),
                        Codec.STRING.optionalFieldOf("Icon").forGetter(EntryData::icon),
                        Codec.STRING.optionalFieldOf("Name").forGetter(EntryData::name),
                        Codec.STRING
                            .optionalFieldOf("Rarity", RewardRarity.COMMON.id())
                            .forGetter(EntryData::rarity))
                    .apply(instance, EntryData::new));
    return dataCodec.comapFlatMap(EntryData::toEntry, EntryData::of);
  }

  public static String normalizeId(String id) {
    if (id == null) {
      return "";
    }

    String text = id.trim().toLowerCase(Locale.ROOT);
    if (!text.isEmpty() && !text.contains(":")) {
      return MINECRAFT_NAMESPACE + text;
    }
    return text;
  }

  public String displayIcon() {
    if (this.icon != null) {
      return this.icon;
    }

    return switch (this.type) {
      case ITEM -> this.id;
      case COMMAND -> "minecraft:paper";
      case LOOT_TABLE -> "minecraft:chest";
      case XP -> "minecraft:experience_bottle";
      case SKIP_DAY -> MOD_NAMESPACE + "skip_day";
      case LOCK_DAY -> MOD_NAMESPACE + "lock_day";
      case EMPTY -> MOD_NAMESPACE + "empty_reward";
    };
  }

  public RewardEntry withCount(int count) {
    return new RewardEntry(
        this.type,
        this.id,
        count,
        this.components,
        this.commands,
        this.icon,
        this.name,
        this.rarity);
  }

  public RewardEntry withRarity(RewardRarity rarity) {
    return new RewardEntry(
        this.type,
        this.id,
        this.count,
        this.components,
        this.commands,
        this.icon,
        this.name,
        rarity);
  }

  public boolean isClaimable() {
    return this.type == RewardType.ITEM
        || this.type == RewardType.COMMAND
        || this.type == RewardType.LOOT_TABLE
        || this.type == RewardType.XP;
  }

  @Override
  public String toString() {
    return switch (this.type) {
      case ITEM -> this.count + "x " + this.id + (this.components != null ? this.components : "");
      case COMMAND -> "command" + this.commands;
      case LOOT_TABLE -> "loot_table[" + this.id + "]";
      case XP -> this.count + " xp";
      default -> this.type.id();
    };
  }

  private record EntryData(
      String type,
      Optional<StoredItem> item,
      Optional<Integer> amount,
      Optional<String> lootTable,
      List<String> commands,
      Optional<String> icon,
      Optional<String> name,
      String rarity) {

    static EntryData of(RewardEntry entry) {
      return new EntryData(
          entry.type().id(),
          entry.type() == RewardType.ITEM
              ? Optional.of(new StoredItem(entry.id(), entry.count(), entry.components()))
              : Optional.empty(),
          entry.type() == RewardType.XP ? Optional.of(entry.count()) : Optional.empty(),
          entry.type() == RewardType.LOOT_TABLE ? Optional.of(entry.id()) : Optional.empty(),
          entry.type() == RewardType.COMMAND ? entry.commands() : List.of(),
          Optional.ofNullable(entry.icon()),
          Optional.ofNullable(entry.name()),
          entry.rarity().id());
    }

    DataResult<RewardEntry> toEntry() {
      RewardType entryType = RewardType.parse(this.type);
      String iconValue = this.icon.orElse(null);
      String nameValue = this.name.orElse(null);
      RewardRarity rarityValue = RewardRarity.parse(this.rarity);
      return switch (entryType) {
        case ITEM ->
            this.item
                .map(
                    stored ->
                        DataResult.success(
                            new RewardEntry(
                                RewardType.ITEM,
                                normalizeId(stored.id()),
                                Math.max(1, stored.count()),
                                stored.components(),
                                List.of(),
                                iconValue,
                                nameValue,
                                rarityValue)))
                .orElseGet(() -> DataResult.error(() -> "Item reward without item"));
        case XP ->
            DataResult.success(
                new RewardEntry(
                    RewardType.XP,
                    "",
                    Math.max(1, this.amount.orElse(1)),
                    null,
                    List.of(),
                    iconValue,
                    nameValue,
                    rarityValue));
        case LOOT_TABLE ->
            this.lootTable
                .map(
                    table ->
                        DataResult.success(
                            new RewardEntry(
                                RewardType.LOOT_TABLE,
                                normalizeId(table),
                                1,
                                null,
                                List.of(),
                                iconValue,
                                nameValue,
                                rarityValue)))
                .orElseGet(() -> DataResult.error(() -> "Loot table reward without loot table"));
        case COMMAND ->
            this.commands.isEmpty()
                ? DataResult.error(() -> "Command reward without commands")
                : DataResult.success(
                    new RewardEntry(
                        RewardType.COMMAND,
                        "",
                        1,
                        null,
                        this.commands,
                        iconValue,
                        nameValue,
                        rarityValue));
        case SKIP_DAY, LOCK_DAY -> DataResult.success(special(entryType));
        case EMPTY ->
            "empty".equals(this.type)
                ? DataResult.success(EMPTY)
                : DataResult.error(() -> "Unknown reward type " + this.type);
      };
    }
  }
}
