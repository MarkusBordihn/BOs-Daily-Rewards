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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.markusbordihn.dailyrewards.data.config.ClassicView;
import de.markusbordihn.dailyrewards.data.rewards.RewardDay;
import de.markusbordihn.dailyrewards.data.track.ScreenStyle;
import de.markusbordihn.dailyrewards.data.track.TrackDefinition;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class LegacyConfigMigratorTest {

  private static final String SHORTENED_DEFAULT_COMMON_JSON_OF_5_3 =
      """
      {
        "automaticRewardPlayers": true,
        "automaticRewardSpecialPlayers": true,
        "rewardTimePerDay": 45,
        "showUnclaimedRewardsOnPlayerJoin": true,
        "showUnclaimedRewardsSpecialOnPlayerJoin": true,
        "showReceivedRewardMessage": false,
        "showReceivedRewardSpecialMessage": false,
        "showRewardClaimCommandMessage": true,
        "showRewardMenuOnPlayerJoin": false,
        "rewardScreenType": "COMPACT",
        "useFillItems": true,
        "normalFillItems": ["minecraft:cooked_beef:16", "minecraft:iron_ingot:8"],
        "rareFillItems": ["minecraft:diamond", "minecraft:quartz:3"],
        "rareFillItemsChance": 7,
        "lootBagFillItems": ["lootbagmod:lootbag"],
        "lootBagFillItemsChance": 15,
        "shuffleRewardsItems": true,
        "shuffleRewardsSpecialItems": false,
        "previewRewardsItems": false,
        "previewRewardsSpecialItems": true,
        "rewardsJanuaryItems": ["minecraft:oak_log:32", "minecraft:cake:1"],
        "rewardsJanuarySpecialItems": ["minecraft:cookie:1"],
        "rewardsJanuarySpecialUsers": [""],
        "rewardsFebruarySpecialItems": ["minecraft:cake:1", "minecraft:cookie:1"],
        "rewardsFebruarySpecialUsers": ["Kaworru", ""],
        "rewardsDecemberItems": ["minecraft:firework_rocket:32", "skip_day"]
      }
      """;

  @Test
  void migratesAllRewardsAndSettings() {
    LegacyConfigMigrator.Result result =
        LegacyConfigMigrator.migrate(JsonParser.parseString(SHORTENED_DEFAULT_COMMON_JSON_OF_5_3).getAsJsonObject());
    assertEquals(List.of("default", "special"), result.trackIds());
    assertEquals("45", result.settings().get("rewardTimePerDay"));
    assertEquals("false", result.settings().get("showReceivedRewardMessage"));
    assertEquals("compact", result.settings().get("classicView"));

    List<String> problems = new ArrayList<>();
    TrackDefinition defaultTrack =
        TrackDefinition.parse("default", result.tracks().get("default"), problems);
    TrackDefinition specialTrack =
        TrackDefinition.parse("special", result.tracks().get("special"), problems);
    assertTrue(problems.isEmpty(), problems.toString());

    assertEquals(ScreenStyle.CLASSIC, defaultTrack.display().screen());
    assertEquals(false, defaultTrack.preview());
    assertEquals(FillSettings.Mode.RANDOM, defaultTrack.rewards().fill().mode());
    assertEquals(2, TrackLogic.baseRewards(defaultTrack, 1).size());
    assertTrue(TrackLogic.baseRewards(defaultTrack, 12).get(1).isSkipDay());

    List<RewardDay> january = TrackLogic.plan(defaultTrack, LocalDate.of(2027, 1, 3), 7L);
    assertEquals(31, january.size(), "2 configured and 29 fill rewards");
    assertTrue(january.stream().noneMatch(RewardDay::isEmpty));

    List<RewardDay> february = TrackLogic.plan(specialTrack, LocalDate.of(2027, 2, 3), 7L);
    assertEquals(28, february.size());
    assertEquals("minecraft:cake", february.get(0).displayEntry().id());
    assertEquals("minecraft:cookie", february.get(1).displayEntry().id());
    assertEquals(
        "minecraft:cake",
        february.get(2).displayEntry().id(),
        "special rewards repeat like in 5.x");
    assertEquals(
        List.of("Kaworru"),
        TrackLogic.playersFor(specialTrack, 2),
        "special rewards keep the player filter");
    assertTrue(TrackLogic.playersFor(specialTrack, 1).isEmpty(), "blank user list means everyone");
    assertEquals(false, specialTrack.notifyReward());
    assertEquals(true, specialTrack.notifyJoin());
    assertEquals(true, defaultTrack.notifyReward());
  }

  @Test
  void noSpecialTrackWithoutSpecialRewards() {
    JsonObject legacy = new JsonObject();
    legacy.addProperty("useFillItems", false);
    LegacyConfigMigrator.Result result = LegacyConfigMigrator.migrate(legacy);
    assertEquals(List.of("default"), result.trackIds());
  }

  @Test
  void badValuesAreReportedAndUseTheDefault() {
    JsonObject legacy =
        JsonParser.parseString(
                "{\"rareFillItemsChance\":\"abc\",\"lootBagFillItemsChance\":\" 9 \","
                    + "\"useFillItems\":\"yes\",\"previewRewardsItems\":{}}")
            .getAsJsonObject();

    LegacyConfigMigrator.Result result = LegacyConfigMigrator.migrate(legacy);

    JsonObject defaultTrack = result.tracks().get("default");
    JsonObject fill = defaultTrack.getAsJsonObject("fill");
    assertEquals(7, fill.get("rare_chance").getAsInt());
    assertEquals(9, fill.get("loot_bag_chance").getAsInt());
    assertTrue(fill.get("enabled").getAsBoolean());
    assertTrue(defaultTrack.get("preview").getAsBoolean());
    assertEquals(2, result.problems().size(), result.problems()::toString);
  }

  @Test
  void migratesTheScreenTypeToTheClassicView() {
    assertEquals(ClassicView.OVERVIEW, ClassicView.parse("DEFAULT_OVERVIEW", null));
    assertEquals(ClassicView.SPECIAL_OVERVIEW, ClassicView.parse("SPECIAL_OVERVIEW", null));
    assertEquals(ClassicView.COMPACT, ClassicView.parse("compact", null));
    assertEquals(null, ClassicView.parse("calendar", null));
    assertEquals(
        ScreenStyle.CLASSIC,
        ScreenStyle.parse("SPECIAL_OVERVIEW", null),
        "5.x view names open the classic screen");
    assertEquals(ScreenStyle.CALENDAR, ScreenStyle.parse("calendar", null));

    JsonObject legacy =
        JsonParser.parseString(
                "{\"rewardScreenType\":\"SPECIAL_OVERVIEW\",\"rewardsJanuaryItems\":[\"minecraft:apple:1\"]}")
            .getAsJsonObject();
    assertEquals(
        "special_overview", LegacyConfigMigrator.migrate(legacy).settings().get("classicView"));
  }
}
