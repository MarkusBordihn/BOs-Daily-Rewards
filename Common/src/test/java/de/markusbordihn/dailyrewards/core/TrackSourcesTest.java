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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.markusbordihn.dailyrewards.core.TrackSources.Origin;
import de.markusbordihn.dailyrewards.core.TrackSources.Resolution;
import de.markusbordihn.dailyrewards.core.TrackSources.Template;
import de.markusbordihn.dailyrewards.data.config.TrackSourceMode;
import de.markusbordihn.dailyrewards.data.rewards.RewardDay;
import de.markusbordihn.dailyrewards.data.rewards.RewardEntry;
import de.markusbordihn.dailyrewards.data.rewards.RewardType;
import de.markusbordihn.dailyrewards.data.track.StoredTrack;
import de.markusbordihn.dailyrewards.data.track.TrackDefinition;
import de.markusbordihn.dailyrewards.data.track.TrackState;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TrackSourcesTest {

  private static JsonObject json(String text) {
    return JsonParser.parseString(text).getAsJsonObject();
  }

  private static StoredTrack stored(String id, String json, String hash) {
    return new StoredTrack(TrackDefinition.parse(id, json(json), new ArrayList<>()), hash);
  }

  @Test
  void importsTemplatesIntoTheWorldOnce() {
    Template template =
        new Template(json("{\"type\":\"streak\",\"days\":[\"apple\"]}"), "login.json");
    Resolution first =
        TrackSources.resolve(Map.of("login", template), Map.of(), TrackSourceMode.WORLD);
    assertEquals(Origin.IMPORTED, first.active().get("login").origin());
    assertEquals(1, first.worldUpdates().size());

    StoredTrack stored = first.worldUpdates().get("login");
    Template changed =
        new Template(json("{\"type\":\"streak\",\"days\":[\"diamond\"]}"), "login.json");
    Resolution second =
        TrackSources.resolve(
            Map.of("login", changed), Map.of("login", stored), TrackSourceMode.WORLD);
    assertEquals(
        Origin.WORLD,
        second.active().get("login").origin(),
        "next start uses the world copy, even if the template changed");
    assertEquals(stored.definition(), second.active().get("login").definition());
    assertTrue(second.worldUpdates().isEmpty());
    assertEquals(1, second.notices().size(), "changed template is reported");
  }

  @Test
  void enforcedTemplatesWin() {
    StoredTrack stored = stored("login", "{\"days\":[\"apple\"]}", "old");
    Template enforced =
        new Template(
            json("{\"enforce\":true,\"type\":\"streak\",\"days\":[\"diamond\"]}"), "login.json");
    Resolution resolution =
        TrackSources.resolve(
            Map.of("login", enforced), Map.of("login", stored), TrackSourceMode.WORLD);
    assertEquals(Origin.CONFIG_ENFORCED, resolution.active().get("login").origin());
    assertEquals(
        "minecraft:diamond",
        resolution
            .worldUpdates()
            .get("login")
            .definition()
            .rewards()
            .days()
            .get(0)
            .displayEntry()
            .id());

    StoredTrack upToDate = resolution.worldUpdates().get("login");
    assertTrue(
        TrackSources.resolve(
            Map.of("login", enforced), Map.of("login", upToDate), TrackSourceMode.WORLD)
            .worldUpdates()
            .isEmpty(),
        "unchanged enforced template needs no world update");

    Template plain = new Template(json("{\"days\":[\"bread\"]}"), "login.json");
    Resolution configMode =
        TrackSources.resolve(
            Map.of("login", plain), Map.of("login", stored), TrackSourceMode.CONFIG);
    assertEquals(Origin.CONFIG_ENFORCED, configMode.active().get("login").origin());
  }

  @Test
  void enforceAcceptsLenientBooleans() {
    assertTrue(new Template(json("{\"enforce\":\"yes\"}"), "login.json").enforce());
    assertTrue(new Template(json("{\"enforce\":\"on\"}"), "login.json").enforce());
    assertTrue(!new Template(json("{\"enforce\":\"no\"}"), "login.json").enforce());
    assertTrue(!new Template(json("{\"enforce\":[true]}"), "login.json").enforce());
    assertTrue(!new Template(json("{}"), "login.json").enforce());
  }

  @Test
  void problemsOfTemplatesAreReported() {
    Template broken =
        new Template(json("{\"type\":\"streak\",\"days\":[\"apple\",\"::\"]}"), "login.json");
    Resolution resolution =
        TrackSources.resolve(Map.of("login", broken), Map.of(), TrackSourceMode.WORLD);
    assertEquals(1, resolution.active().get("login").problems().size());
  }

  @Test
  void worldOnlyTracksStay() {
    StoredTrack stored = stored("custom", "{\"days\":[\"apple\"]}", "");
    Resolution resolution =
        TrackSources.resolve(Map.of(), Map.of("custom", stored), TrackSourceMode.WORLD);
    assertEquals(Origin.WORLD, resolution.active().get("custom").origin());
  }

  @Test
  void editorSetsAndClearsDays() {
    TrackDefinition streak =
        TrackDefinition.parse(
            "streak",
            json("{\"type\":\"streak\",\"days\":[\"apple\",\"bread\"]}"),
            new ArrayList<>());
    assertEquals(2, streak.rewards().cycleLength());
    TrackDefinition edited =
        TrackEditor.setDay(
            streak,
            1,
            4,
            RewardDay.of(
                RewardEntry.item("minecraft:diamond_sword", 1, "[minecraft:damage=3]")));
    assertEquals(5, edited.rewards().days().size());
    assertTrue(edited.rewards().days().get(2).isEmpty());
    assertEquals(
        "[minecraft:damage=3]", edited.rewards().days().get(4).displayEntry().components());
    assertEquals(5, edited.rewards().cycleLength(), "cycle is extended to the new day");
    assertEquals(2, streak.rewards().days().size(), "original is not changed");

    TrackDefinition cleared = TrackEditor.setDay(edited, 1, 4, null);
    assertEquals(2, cleared.rewards().days().size(), "trailing empty days are removed");
    assertEquals(5, cleared.rewards().cycleLength(), "clearing a day keeps the cycle");
  }

  @Test
  void editorUsesMonthOfMonthlyTracks() {
    TrackDefinition monthly =
        TrackDefinition.parse(
            "monthly",
            json(
                "{\"type\":\"monthly\",\"months\":{\"december\":[\"cake\"],\"2\":{\"rewards\":[\"apple\"],\"players\":[\"Kaworru\"]}}}"),
            new ArrayList<>());
    TrackDefinition edited =
        TrackEditor.setDay(monthly, 12, 1, RewardDay.of(RewardEntry.item("minecraft:bread", 8)));
    assertEquals(2, edited.rewards().months().get(12).size());
    assertEquals(8, edited.rewards().months().get(12).get(1).displayEntry().count());
    TrackDefinition february = TrackEditor.setDay(monthly, 2, 0, RewardDay.of(RewardEntry.xp(50)));
    assertEquals(
        RewardType.XP, february.rewards().months().get(2).get(0).displayEntry().type());
    assertEquals(List.of("Kaworru"), TrackLogic.playersFor(february, 2), "month players are kept");
    TrackDefinition march =
        TrackEditor.setDay(monthly, 3, 0, RewardDay.of(RewardEntry.item("minecraft:egg", 1)));
    assertEquals(1, march.rewards().months().get(3).size());
    assertThrows(IllegalArgumentException.class, () -> TrackEditor.setDay(monthly, 13, 0, null));
  }

  @Test
  void editedMonthOfEveryMonthTrackOnlyChangesThatMonth() {
    TrackDefinition monthly =
        TrackDefinition.parse(
            "monthly",
            json("{\"type\":\"monthly\",\"days\":[\"apple\",\"bread\"]}"),
            new ArrayList<>());
    TrackDefinition edited =
        TrackEditor.setDay(monthly, 12, 0, RewardDay.of(RewardEntry.item("minecraft:cake", 1)));
    assertEquals(
        "minecraft:cake", edited.rewards().months().get(12).get(0).displayEntry().id());
    assertEquals(
        "minecraft:apple", edited.rewards().months().get(11).get(0).displayEntry().id());
  }

  @Test
  void brokenFilesDoNotStopTheServer() {
    Template broken =
        new Template(
            json("{\"type\":\"streak\",\"title\":{\"x\":1},\"days\":[\"apple\"]}"), "broken.json");
    Template good = new Template(json("{\"type\":\"streak\",\"days\":[\"apple\"]}"), "good.json");
    Resolution resolution =
        TrackSources.resolve(
            Map.of("broken", broken, "good", good), Map.of(), TrackSourceMode.WORLD);
    assertTrue(resolution.active().containsKey("good"));
    assertTrue(!resolution.active().containsKey("broken"));
    assertEquals(1, resolution.invalid().get("broken").problems().size());

    Template brokenEnforced =
        new Template(
            json("{\"enforce\":true,\"type\":\"streak\",\"players\":[{\"a\":1}]}"), "login.json");
    StoredTrack stored = stored("login", "{\"type\":\"streak\",\"days\":[\"apple\"]}", "old");
    Resolution fallback =
        TrackSources.resolve(
            Map.of("login", brokenEnforced), Map.of("login", stored), TrackSourceMode.WORLD);
    assertEquals(
        stored.definition(),
        fallback.active().get("login").definition(),
        "an enforced broken file keeps the last working world copy");
    assertTrue(fallback.worldUpdates().isEmpty());
  }

  @Test
  void invalidWordsNameTheFieldTheValueAndTheAcceptedWords() {
    Map<String, String> expectedProblems =
        Map.of(
            "{\"type\":\"streak\",\"shuffle\":\"maybe\",\"days\":[\"apple\"]}",
            "Invalid value for shuffle: \"maybe\", use true or false. The track file is ignored.",
            "{\"type\":\"streak\",\"online_minutes\":\"ten\",\"days\":[\"apple\"]}",
            "Invalid value for online_minutes: \"ten\", use a whole number. The track file is"
                + " ignored.",
            "{\"type\":\"monthly\",\"fill\":{\"rare_chance\":\"often\"}}",
            "Invalid value for fill.rare_chance: \"often\", use a whole number. The track file is"
                + " ignored.");
    expectedProblems.forEach(
        (trackJson, expectedProblem) -> {
          Resolution resolution =
              TrackSources.resolve(
                  Map.of("login", new Template(json(trackJson), "tracks/login.json")),
                  Map.of(),
                  TrackSourceMode.WORLD);
          assertEquals(
              List.of(expectedProblem), resolution.invalid().get("login").problems(), trackJson);
        });
  }

  @Test
  void configModeRemovesTracksWithoutFile() {
    StoredTrack stored = stored("old", "{\"days\":[\"apple\"]}", "hash");
    Resolution config =
        TrackSources.resolve(Map.of(), Map.of("old", stored), TrackSourceMode.CONFIG);
    assertTrue(config.active().isEmpty());
    assertEquals(List.of("old"), config.removed());

    Resolution world = TrackSources.resolve(Map.of(), Map.of("old", stored), TrackSourceMode.WORLD);
    assertTrue(world.active().containsKey("old"), "world mode keeps the track");
    assertEquals(1, world.notices().size(), "world mode tells the admin that the file is gone");
  }

  @Test
  void editingKeepsFillOfOtherDays() {
    TrackDefinition random =
        TrackDefinition.parse(
            "default",
            json("{\"type\":\"monthly\",\"fill\":{\"mode\":\"random\",\"normal\":[\"bread\"]}}"),
            new ArrayList<>());
    TrackDefinition edited =
        TrackEditor.setDay(random, 5, 14, RewardDay.of(RewardEntry.item("minecraft:diamond", 1)));
    List<RewardDay> plan = TrackLogic.plan(edited, LocalDate.of(2026, 5, 1), 1L);
    assertEquals(31, plan.size());
    assertTrue(
        plan.stream().noneMatch(RewardDay::isEmpty), "days before the edited day are filled");
    assertEquals("minecraft:diamond", plan.get(14).displayEntry().id());

    TrackDefinition repeat =
        TrackDefinition.parse(
            "special",
            json("{\"type\":\"monthly\",\"days\":[\"cake\"],\"fill\":{\"mode\":\"repeat\"}}"),
            new ArrayList<>());
    TrackDefinition repeatEdited =
        TrackEditor.setDay(repeat, 5, 2, RewardDay.of(RewardEntry.item("minecraft:diamond", 1)));
    List<RewardDay> repeatPlan =
        TrackLogic.plan(repeatEdited, LocalDate.of(2026, 5, 1), 1L);
    assertEquals("minecraft:cake", repeatPlan.get(1).displayEntry().id());
    assertEquals("minecraft:diamond", repeatPlan.get(2).displayEntry().id());
  }

  @Test
  void playerAccess() {
    TrackDefinition special =
        TrackDefinition.parse(
            "special",
            json(
                "{\"type\":\"monthly\",\"months\":{\"1\":{\"rewards\":[\"cake\"],\"players\":[\"Alex\"]}}}"),
            new ArrayList<>());
    TrackDefinition added = TrackEditor.addPlayer(special, "1234-uuid");
    assertEquals(List.of("1234-uuid"), added.players());
    assertEquals(List.of("Alex", "1234-uuid"), TrackLogic.playersFor(added, 1));
    assertEquals(
        added.players(),
        TrackEditor.addPlayer(added, "1234-UUID").players(),
        "no duplicates");
    TrackDefinition removed = TrackEditor.removePlayer(added, "1234-uuid");
    assertTrue(removed.players().isEmpty());
    assertEquals(List.of("Alex"), TrackLogic.playersFor(removed, 1));
    assertTrue(TrackLogic.playersFor(TrackEditor.clearPlayers(added), 1).isEmpty());
  }

  @Test
  void changedTimeZoneDoesNotGiveASecondReward() {
    TrackState state = TrackState.EMPTY.withLastRewardDate("2026-05-02");
    assertTrue(TrackLogic.wasRewardedOn(state, LocalDate.of(2026, 5, 1)));
    assertTrue(TrackLogic.wasRewardedOn(state, LocalDate.of(2026, 5, 2)));
    assertTrue(!TrackLogic.wasRewardedOn(state, LocalDate.of(2026, 5, 3)));
  }
}
