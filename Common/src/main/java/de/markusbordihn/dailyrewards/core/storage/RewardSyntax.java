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

package de.markusbordihn.dailyrewards.core.storage;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import de.markusbordihn.dailyrewards.data.rewards.RewardDay;
import de.markusbordihn.dailyrewards.data.rewards.RewardEntry;
import de.markusbordihn.dailyrewards.data.rewards.RewardRarity;
import de.markusbordihn.dailyrewards.data.rewards.RewardType;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class RewardSyntax {

  private RewardSyntax() {}

  public static RewardDay parseDay(JsonElement element) {
    if (element == null || element.isJsonNull()) {
      return RewardDay.EMPTY;
    }

    if (element.isJsonArray()) {
      List<RewardEntry> entries = new ArrayList<>();
      for (JsonElement entryElement : element.getAsJsonArray()) {
        entries.add(parseEntry(entryElement));
      }
      return new RewardDay(entries);
    }
    return new RewardDay(List.of(parseEntry(element)));
  }

  public static JsonElement dayToJson(RewardDay day) {
    List<RewardEntry> entries = day.entries();
    if (entries.isEmpty()) {
      return entryToJson(RewardEntry.EMPTY);
    }

    if (entries.size() == 1) {
      return entryToJson(entries.get(0));
    }

    JsonArray entryList = new JsonArray();
    entries.forEach(entry -> entryList.add(entryToJson(entry)));
    return entryList;
  }

  public static RewardEntry parseEntry(JsonElement element) {
    if (element == null || element.isJsonNull()) {
      return RewardEntry.EMPTY;
    }

    if (element.isJsonPrimitive()) {
      return parseShorthand(element.getAsString());
    }

    if (!element.isJsonObject()) {
      throw new IllegalArgumentException("Reward must be a string or an object: " + element);
    }

    return parseObject(element.getAsJsonObject());
  }

  public static RewardEntry parseShorthand(String value) {
    if (value == null || value.isBlank()) {
      return RewardEntry.EMPTY;
    }

    String text = value.trim();
    RewardType specialType = parseSpecialType(text);
    if (specialType != null) {
      return RewardEntry.special(specialType);
    }

    String nbt = null;
    int nbtStart = text.indexOf('{');
    int nbtEnd = text.lastIndexOf('}');
    if (nbtStart > 0 && nbtEnd > nbtStart) {
      nbt = text.substring(nbtStart, nbtEnd + 1);
      text = text.substring(0, nbtStart) + text.substring(nbtEnd + 1);
    }

    // Count with "*" (new) or with ":" (Daily Rewards 5.x).
    int count = 1;
    int starIndex = text.lastIndexOf('*');
    if (starIndex > 0) {
      count = parseCount(text.substring(starIndex + 1), value);
      text = text.substring(0, starIndex);
    } else if (text.chars().filter(character -> character == ':').count() == 2) {
      int colonIndex = text.lastIndexOf(':');
      count = parseCount(text.substring(colonIndex + 1), value);
      text = text.substring(0, colonIndex);
    } else if (text.startsWith(":") || text.endsWith(":")) {
      throw new IllegalArgumentException("Invalid item id: " + value);
    }
    text = text.trim().toLowerCase(Locale.ROOT);
    if (text.isEmpty() || !text.matches("[a-z0-9_.\\-]+(:[a-z0-9_./\\-]+)?")) {
      throw new IllegalArgumentException("Invalid item id: " + value);
    }
    return RewardEntry.item(text, count, nbt);
  }

  public static JsonElement entryToJson(RewardEntry entry) {
    if (entry.type() == RewardType.ITEM
        && entry.nbt() == null
        && entry.name() == null
        && entry.icon() == null
        && entry.rarity() == RewardRarity.COMMON) {
      return new JsonPrimitive(entry.count() > 1 ? entry.id() + "*" + entry.count() : entry.id());
    }

    JsonObject json = new JsonObject();
    switch (entry.type()) {
      case ITEM -> {
        json.addProperty("item", entry.id());
        json.addProperty("count", entry.count());
        if (entry.nbt() != null) {
          json.addProperty("nbt", entry.nbt());
        }
      }
      case XP -> json.addProperty("xp", entry.count());
      case LOOT_TABLE -> json.addProperty("loot_table", entry.id());
      case COMMAND -> {
        JsonArray commandList = new JsonArray();
        entry.commands().forEach(commandList::add);
        json.add("commands", commandList);
      }
      case SKIP_DAY, LOCK_DAY, EMPTY -> {
        return new JsonPrimitive(entry.type().id());
      }
    }
    if (entry.icon() != null) {
      json.addProperty("icon", entry.icon());
    }
    if (entry.name() != null) {
      json.addProperty("name", entry.name());
    }
    if (entry.rarity() != RewardRarity.COMMON) {
      json.addProperty("rarity", entry.rarity().id());
    }
    return json;
  }

  private static RewardEntry parseObject(JsonObject object) {
    String icon = JsonValues.getString(object, "icon", null);
    String name = JsonValues.getString(object, "name", null);
    RewardRarity rarity = RewardRarity.parse(JsonValues.getString(object, "rarity", null));

    if (object.has("special")) {
      RewardType specialType = parseSpecialType(JsonValues.getString(object, "special", null));
      if (specialType == null) {
        throw new IllegalArgumentException("Unknown special reward: " + object.get("special"));
      }

      return RewardEntry.special(specialType);
    }

    if (object.has("item")) {
      RewardEntry base = parseShorthand(JsonValues.getString(object, "item", null));
      if (base.type() != RewardType.ITEM) {
        return base;
      }

      int count = JsonValues.getInt(object, "count", base.count(), RewardSyntax::reject);
      String nbt = object.has("nbt") ? nbtToString(object.get("nbt")) : base.nbt();
      return new RewardEntry(
          RewardType.ITEM, base.id(), Math.max(1, count), nbt, List.of(), icon, name, rarity);
    }

    if (object.has("command") || object.has("commands")) {
      List<String> commands = readCommands(object);
      if (commands.isEmpty()) {
        throw new IllegalArgumentException("Command reward without command: " + object);
      }

      return new RewardEntry(RewardType.COMMAND, "", 1, null, commands, icon, name, rarity);
    }

    if (object.has("loot_table")) {
      return new RewardEntry(
          RewardType.LOOT_TABLE,
          RewardEntry.normalizeId(JsonValues.getString(object, "loot_table", null)),
          1,
          null,
          List.of(),
          icon,
          name,
          rarity);
    }

    if (object.has("xp")) {
      return new RewardEntry(
          RewardType.XP,
          "",
          Math.max(1, JsonValues.getInt(object, "xp", 1, RewardSyntax::reject)),
          null,
          List.of(),
          icon,
          name,
          rarity);
    }

    throw new IllegalArgumentException("Unknown reward definition: " + object);
  }

  private static List<String> readCommands(JsonObject object) {
    List<String> commands = new ArrayList<>();
    if (object.has("command")) {
      commands.add(object.get("command").getAsString());
    }
    if (object.has("commands") && object.get("commands").isJsonArray()) {
      for (JsonElement command : object.getAsJsonArray("commands")) {
        commands.add(command.getAsString());
      }
    }
    commands.removeIf(command -> command == null || command.isBlank());
    return commands;
  }

  private static void reject(String problem) {
    throw new IllegalArgumentException(problem);
  }

  private static int parseCount(String value, String original) {
    try {
      int count = Integer.parseInt(value.trim());
      if (count < 1) {
        throw new IllegalArgumentException("Item count must be at least 1: " + original);
      }

      return count;
    } catch (NumberFormatException exception) {
      throw new IllegalArgumentException("Invalid item count: " + original);
    }
  }

  private static RewardType parseSpecialType(String value) {
    if (value == null) {
      return null;
    }

    String text = value.trim().toLowerCase(Locale.ROOT);
    if (text.startsWith(RewardEntry.MOD_NAMESPACE)) {
      text = text.substring(RewardEntry.MOD_NAMESPACE.length());
    }
    return switch (text) {
      case "skip_day" -> RewardType.SKIP_DAY;
      case "lock_day" -> RewardType.LOCK_DAY;
      case "empty", "empty_reward", "none" -> RewardType.EMPTY;
      default -> null;
    };
  }

  private static String nbtToString(JsonElement nbtElement) {
    if (nbtElement == null || nbtElement.isJsonNull()) {
      return null;
    }

    return nbtElement.isJsonPrimitive() ? nbtElement.getAsString() : nbtElement.toString();
  }
}
