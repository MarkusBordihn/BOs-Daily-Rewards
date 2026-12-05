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

package de.markusbordihn.dailyrewards.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import de.markusbordihn.dailyrewards.core.storage.JsonValues;
import de.markusbordihn.dailyrewards.data.config.ClassicView;
import de.markusbordihn.dailyrewards.data.track.MissedDayPolicy;
import de.markusbordihn.dailyrewards.data.track.ScreenStyle;
import de.markusbordihn.dailyrewards.data.track.TrackType;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class LegacyConfigMigrator {

  public static final String DEFAULT_TRACK_ID = "default";
  public static final String SPECIAL_TRACK_ID = "special";

  private static final String[] MONTHS = {
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December"
  };

  private LegacyConfigMigrator() {}

  public static Result migrate(JsonObject legacy) {
    Map<String, JsonObject> tracks = new LinkedHashMap<>();
    Map<String, String> settings = new LinkedHashMap<>();
    List<String> problems = new ArrayList<>();

    copySetting(legacy, settings, "rewardTimePerDay");
    copySetting(legacy, settings, "showUnclaimedRewardsOnPlayerJoin");
    copySetting(legacy, settings, "showReceivedRewardMessage");
    copySetting(legacy, settings, "showRewardClaimCommandMessage");
    copySetting(legacy, settings, "showRewardMenuOnPlayerJoin");
    if (legacy.has("rewardScreenType")) {
      settings.put(
          "classicView",
          ClassicView.parse(
                  JsonValues.getString(legacy, "rewardScreenType", null), ClassicView.COMPACT)
              .id());
    }

    JsonObject defaultTrack = new JsonObject();
    defaultTrack.addProperty("title", "Daily Rewards");
    defaultTrack.addProperty("icon", "minecraft:chest");
    defaultTrack.addProperty("type", TrackType.MONTHLY.id());
    defaultTrack.addProperty("screen", ScreenStyle.CLASSIC.id());
    defaultTrack.addProperty("missed_days", MissedDayPolicy.KEEP.id());
    defaultTrack.addProperty("order", 0);
    defaultTrack.addProperty(
        "auto_reward",
        JsonValues.getBoolean(legacy, "automaticRewardPlayers", true, problems::add));
    defaultTrack.addProperty(
        "preview", JsonValues.getBoolean(legacy, "previewRewardsItems", true, problems::add));
    defaultTrack.addProperty(
        "shuffle", JsonValues.getBoolean(legacy, "shuffleRewardsItems", true, problems::add));

    JsonObject fill = new JsonObject();
    fill.addProperty(
        "enabled", JsonValues.getBoolean(legacy, "useFillItems", true, problems::add));
    fill.addProperty("mode", FillSettings.Mode.RANDOM.id());
    fill.add("normal", copyList(legacy, "normalFillItems"));
    fill.add("rare", copyList(legacy, "rareFillItems"));
    fill.addProperty(
        "rare_chance", JsonValues.getInt(legacy, "rareFillItemsChance", 7, problems::add));
    fill.add("loot_bag", copyList(legacy, "lootBagFillItems"));
    fill.addProperty(
        "loot_bag_chance",
        JsonValues.getInt(legacy, "lootBagFillItemsChance", 15, problems::add));
    defaultTrack.add("fill", fill);

    JsonObject defaultMonths = new JsonObject();
    for (String month : MONTHS) {
      defaultMonths.add(
          month.toLowerCase(Locale.ROOT), copyList(legacy, "rewards" + month + "Items"));
    }
    defaultTrack.add("months", defaultMonths);
    tracks.put(DEFAULT_TRACK_ID, defaultTrack);

    JsonObject specialMonths = new JsonObject();
    boolean hasSpecialRewards = false;
    for (String month : MONTHS) {
      JsonArray rewards = copyList(legacy, "rewards" + month + "SpecialItems");
      JsonArray players = copyList(legacy, "rewards" + month + "SpecialUsers");
      hasSpecialRewards |= !rewards.isEmpty();
      JsonObject monthObject = new JsonObject();
      monthObject.add("rewards", rewards);
      if (!players.isEmpty()) {
        monthObject.add("players", players);
      }
      specialMonths.add(month.toLowerCase(Locale.ROOT), monthObject);
    }
    if (hasSpecialRewards) {
      JsonObject specialTrack = new JsonObject();
      specialTrack.addProperty("title", "Special Rewards");
      specialTrack.addProperty("icon", "minecraft:nether_star");
      specialTrack.addProperty("type", TrackType.MONTHLY.id());
      specialTrack.addProperty("screen", ScreenStyle.CLASSIC.id());
      specialTrack.addProperty("missed_days", MissedDayPolicy.KEEP.id());
      specialTrack.addProperty("order", 1);
      specialTrack.addProperty(
          "auto_reward",
          JsonValues.getBoolean(legacy, "automaticRewardSpecialPlayers", true, problems::add));
      specialTrack.addProperty(
          "preview",
          JsonValues.getBoolean(legacy, "previewRewardsSpecialItems", true, problems::add));
      specialTrack.addProperty(
          "notify_join",
          JsonValues.getBoolean(
              legacy, "showUnclaimedRewardsSpecialOnPlayerJoin", true, problems::add));
      specialTrack.addProperty(
          "notify_reward",
          JsonValues.getBoolean(legacy, "showReceivedRewardSpecialMessage", true, problems::add));
      specialTrack.addProperty(
          "shuffle",
          JsonValues.getBoolean(legacy, "shuffleRewardsSpecialItems", false, problems::add));
      JsonObject specialFill = new JsonObject();
      specialFill.addProperty("mode", FillSettings.Mode.REPEAT.id());
      specialTrack.add("fill", specialFill);
      specialTrack.add("months", specialMonths);
      tracks.put(SPECIAL_TRACK_ID, specialTrack);
    }
    return new Result(tracks, settings, problems);
  }

  // daily_rewards.cfg validates and reports the copied values itself.
  private static void copySetting(JsonObject legacy, Map<String, String> settings, String key) {
    String value = JsonValues.getString(legacy, key, null);
    if (value != null) {
      settings.put(key, value);
    }
  }

  private static JsonArray copyList(JsonObject legacy, String key) {
    JsonArray result = new JsonArray();
    JsonElement element = legacy.get(key);
    if (element != null && element.isJsonArray()) {
      for (JsonElement entry : element.getAsJsonArray()) {
        String value = entry.isJsonPrimitive() ? entry.getAsString().trim() : "";
        if (!value.isEmpty()) {
          result.add(new JsonPrimitive(value));
        }
      }
    }
    return result;
  }

  public record Result(
      Map<String, JsonObject> tracks, Map<String, String> settings, List<String> problems) {
    public List<String> trackIds() {
      return List.copyOf(this.tracks.keySet());
    }
  }
}
