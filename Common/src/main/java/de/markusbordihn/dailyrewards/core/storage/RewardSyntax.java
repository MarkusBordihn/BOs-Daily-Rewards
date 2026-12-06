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
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Consumer;

public final class RewardSyntax {

  private static final String LEGACY_NBT_FIELD = "nbt";
  private static final String COMPONENTS_EXAMPLE = "minecraft:diamond_sword[minecraft:damage=10]";

  private static BiFunction<String, String, Optional<String>> legacyNbtConverter =
      (id, legacyNbt) -> Optional.empty();
  private static BiFunction<String, String, Optional<String>> minecraft1211ComponentsConverter =
      (id, components) -> Optional.empty();

  private RewardSyntax() {}

  public static void setLegacyNbtConverter(
      BiFunction<String, String, Optional<String>> legacyNbtConverter) {
    RewardSyntax.legacyNbtConverter = legacyNbtConverter;
  }

  public static void setMinecraft1211ComponentsConverter(
      BiFunction<String, String, Optional<String>> minecraft1211ComponentsConverter) {
    RewardSyntax.minecraft1211ComponentsConverter = minecraft1211ComponentsConverter;
  }

  public static RewardDay parseDay(JsonElement element) {
    return parseDay(element, RewardSyntax::reject);
  }

  public static RewardDay parseDay(JsonElement element, Consumer<String> problems) {
    if (element == null || element.isJsonNull()) {
      return RewardDay.EMPTY;
    }

    if (element.isJsonArray()) {
      List<RewardEntry> entries = new ArrayList<>();
      for (JsonElement entryElement : element.getAsJsonArray()) {
        entries.add(parseEntry(entryElement, problems));
      }
      return new RewardDay(entries);
    }
    return new RewardDay(List.of(parseEntry(element, problems)));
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
    return parseEntry(element, RewardSyntax::reject);
  }

  public static RewardEntry parseEntry(JsonElement element, Consumer<String> problems) {
    if (element == null || element.isJsonNull()) {
      return RewardEntry.EMPTY;
    }

    if (element.isJsonPrimitive()) {
      return parseShorthand(element.getAsString(), problems);
    }

    if (!element.isJsonObject()) {
      throw new IllegalArgumentException("Reward must be a string or an object: " + element);
    }

    return parseObject(element.getAsJsonObject(), problems);
  }

  public static RewardEntry parseShorthand(String value) {
    return parseShorthand(value, RewardSyntax::reject);
  }

  public static RewardEntry parseShorthand(String value, Consumer<String> problems) {
    if (value == null || value.isBlank()) {
      return RewardEntry.EMPTY;
    }

    String text = value.trim();
    RewardType specialType = parseSpecialType(text);
    if (specialType != null) {
      return RewardEntry.special(specialType);
    }

    String components = null;
    String legacyNbt = null;
    int componentsStart = text.indexOf('[');
    int componentsEnd = text.lastIndexOf(']');
    int legacyNbtStart = text.indexOf('{');
    int legacyNbtEnd = text.lastIndexOf('}');
    if (legacyNbtStart > 0
        && legacyNbtEnd > legacyNbtStart
        && (componentsStart < 0 || legacyNbtStart < componentsStart)) {
      legacyNbt = text.substring(legacyNbtStart, legacyNbtEnd + 1);
      text = text.substring(0, legacyNbtStart) + text.substring(legacyNbtEnd + 1);
    } else if (componentsStart > 0 && componentsEnd > componentsStart) {
      components = text.substring(componentsStart, componentsEnd + 1);
      text = text.substring(0, componentsStart) + text.substring(componentsEnd + 1);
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
    if (legacyNbt != null) {
      components =
          convertLegacyNbt(
              RewardEntry.normalizeId(text),
              legacyNbt,
              "Item NBT " + legacyNbt + " in \"" + value + "\"",
              problems);
    } else if (components != null) {
      components =
          convertMinecraft1211Components(
              RewardEntry.normalizeId(text),
              components,
              "Item components " + components + " in \"" + value + "\"",
              problems);
    }
    return RewardEntry.item(text, count, components);
  }

  public static JsonElement entryToJson(RewardEntry entry) {
    if (entry.type() == RewardType.ITEM
        && entry.name() == null
        && entry.icon() == null
        && entry.rarity() == RewardRarity.COMMON) {
      return new JsonPrimitive(
          entry.count() > 1 ? itemText(entry) + "*" + entry.count() : itemText(entry));
    }

    JsonObject json = new JsonObject();
    switch (entry.type()) {
      case ITEM -> {
        json.addProperty("item", itemText(entry));
        json.addProperty("count", entry.count());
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

  private static String itemText(RewardEntry entry) {
    return entry.components() == null ? entry.id() : entry.id() + entry.components();
  }

  private static String convertLegacyNbt(
      String id, String legacyNbt, String source, Consumer<String> problems) {
    Optional<String> components = legacyNbtConverter.apply(id, legacyNbt);
    if (components.isPresent()) {
      problems.accept(
          source
              + " uses the NBT syntax of Minecraft 1.20.4 and older and was converted to \""
              + id
              + components.get()
              + "\". Please use this [components] syntax in the file.");
      return components.get();
    }

    problems.accept(
        source
            + " uses the NBT syntax of Minecraft 1.20.4 and older and was ignored. Use the"
            + " [components] syntax instead, e.g. \""
            + COMPONENTS_EXAMPLE
            + "\".");
    return null;
  }

  private static String convertMinecraft1211Components(
      String id, String components, String source, Consumer<String> problems) {
    Optional<String> convertedComponents = minecraft1211ComponentsConverter.apply(id, components);
    if (convertedComponents.isEmpty()) {
      return components;
    }

    problems.accept(
        source
            + " uses the component syntax of Minecraft 1.21.1 and was converted to \""
            + id
            + convertedComponents.get()
            + "\". Please use this syntax in the file.");
    return convertedComponents.get();
  }

  private static RewardEntry parseObject(JsonObject object, Consumer<String> problems) {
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
      RewardEntry base = parseShorthand(JsonValues.getString(object, "item", null), problems);
      if (base.type() != RewardType.ITEM) {
        return base;
      }

      int count = JsonValues.getInt(object, "count", base.count(), RewardSyntax::reject);
      String components = base.components();
      String legacyNbt = legacyNbtToString(object.get(LEGACY_NBT_FIELD));
      if (legacyNbt != null) {
        components =
            convertLegacyNbt(
                base.id(),
                legacyNbt,
                "Field \"" + LEGACY_NBT_FIELD + "\" " + legacyNbt + " of " + base.id(),
                problems);
      }
      return new RewardEntry(
          RewardType.ITEM,
          base.id(),
          Math.max(1, count),
          components,
          List.of(),
          icon,
          name,
          rarity);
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

  private static String legacyNbtToString(JsonElement legacyNbtElement) {
    if (legacyNbtElement == null || legacyNbtElement.isJsonNull()) {
      return null;
    }

    String legacyNbt =
        legacyNbtElement.isJsonPrimitive()
            ? legacyNbtElement.getAsString()
            : legacyNbtElement.toString();
    return legacyNbt.isBlank() ? null : legacyNbt;
  }
}
