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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import de.markusbordihn.dailyrewards.data.rewards.PendingReward;
import de.markusbordihn.dailyrewards.data.rewards.RewardDay;
import de.markusbordihn.dailyrewards.data.rewards.RewardRarity;
import de.markusbordihn.dailyrewards.data.track.DayState;
import de.markusbordihn.dailyrewards.data.track.MissedDayPolicy;
import de.markusbordihn.dailyrewards.data.track.TrackDefinition;
import de.markusbordihn.dailyrewards.data.track.TrackState;
import de.markusbordihn.dailyrewards.data.track.TrackType;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PresetTracksTest {

  private static final Map<String, List<String>> PRESETS =
      Map.of(
          "classic", List.of("default", "special"),
          "modern", List.of("monthly", "login_streak", "advent", "christmas", "welcome_package"),
          "server",
          List.of("login_streak", "monthly_commands", "advent", "christmas", "welcome_package"));
  private static final long SEED = 42L;

  private static TrackLogic.GrantResult grantOn(
      TrackDefinition track, TrackState state, LocalDate date) {
    return TrackLogic.grant(track, state, date, planOn(track, state, date));
  }

  private static List<RewardDay> planOn(TrackDefinition track, TrackState state, LocalDate date) {
    return TrackLogic.plan(track, date, SEED, TrackLogic.unlockedDays(track, state, date));
  }

  private static int expectedDayIndex(TrackDefinition track, LocalDate date, int grantsInPeriod) {
    if (track.missedDays() == MissedDayPolicy.CALENDAR) {
      return TrackLogic.calendarIndex(track, date);
    }
    if (track.type() == TrackType.STREAK) {
      return grantsInPeriod % track.rewards().cycleLength();
    }
    return grantsInPeriod;
  }

  private static TrackDefinition loadPreset(String preset, String file) throws Exception {
    String resource = "/presets/daily_rewards/" + preset + "/" + file + ".json";
    try (InputStream inputStream = PresetTracksTest.class.getResourceAsStream(resource)) {
      assertNotNull(inputStream, "Missing " + resource);
      try (Reader reader = new InputStreamReader(inputStream, StandardCharsets.UTF_8)) {
        List<String> problems = new ArrayList<>();
        TrackDefinition track =
            TrackDefinition.parse(file, JsonParser.parseReader(reader).getAsJsonObject(), problems);
        assertTrue(problems.isEmpty(), resource + ": " + problems);
        return track;
      }
    }
  }

  private static boolean isHighlight(RewardDay day) {
    return day.displayEntry().rarity().compareTo(RewardRarity.RARE) >= 0;
  }

  @Test
  void presetsParseWithoutProblems() throws Exception {
    for (Map.Entry<String, List<String>> preset : PRESETS.entrySet()) {
      for (String file : preset.getValue()) {
        TrackDefinition track = loadPreset(preset.getKey(), file);
        String resource = preset.getKey() + "/" + file;
        assertTrue(track.enabled(), resource + " is disabled");
        LocalDate date =
            track.type() == TrackType.EVENT
                ? LocalDate.parse("2026-" + track.eventWindow().startText())
                : LocalDate.of(2026, 9, 24);
        List<RewardDay> plan = TrackLogic.plan(track, date, 99L);
        assertEquals(TrackLogic.periodLength(track, date), plan.size(), resource);
        assertTrue(plan.stream().noneMatch(RewardDay::isEmpty), resource + " has empty days");
      }
    }
  }

  @Test
  void adventPresetHasTwentyFourDoorsWithStNicholasAndChristmasEve() throws Exception {
    for (String preset : List.of("modern", "server")) {
      TrackDefinition track = loadPreset(preset, "advent");
      LocalDate december1 = LocalDate.of(2026, 12, 1);
      assertEquals(MissedDayPolicy.CALENDAR, track.missedDays());
      assertFalse(TrackLogic.isActive(track, december1.minusDays(1)));
      assertTrue(TrackLogic.isActive(track, december1));
      assertTrue(TrackLogic.isActive(track, LocalDate.of(2026, 12, 24)));
      assertFalse(TrackLogic.isActive(track, LocalDate.of(2026, 12, 25)));

      List<RewardDay> plan = TrackLogic.plan(track, december1, 0L);
      assertEquals(24, plan.size());
      List<Integer> highlights = new ArrayList<>();
      for (int day = 0; day < plan.size(); day++) {
        if (isHighlight(plan.get(day))) {
          highlights.add(day + 1);
        }
      }
      assertEquals(List.of(6, 24), highlights, preset);
      assertEquals(3, plan.get(5).entries().size(), "St. Nicholas fills the boots");
      assertEquals("minecraft:leather_boots", plan.get(5).displayEntry().id());
      assertEquals("minecraft:elytra", plan.get(23).displayEntry().id());
    }
  }

  @Test
  void christmasPresetStartsAfterAdvent() throws Exception {
    for (String preset : List.of("modern", "server")) {
      TrackDefinition track = loadPreset(preset, "christmas");
      LocalDate december25 = LocalDate.of(2026, 12, 25);
      assertFalse(TrackLogic.isActive(track, december25.minusDays(1)));
      assertTrue(TrackLogic.isActive(track, december25));
      assertTrue(TrackLogic.isActive(track, december25.plusDays(1)));
      assertFalse(TrackLogic.isActive(track, december25.plusDays(2)));

      List<RewardDay> plan = TrackLogic.plan(track, december25, 0L);
      assertEquals(2, plan.size());
      assertTrue(plan.stream().allMatch(PresetTracksTest::isHighlight), preset);
    }
  }

  @Test
  @DisplayName("Every preset grants one reward per played day for 45 days and never tomorrow's")
  void everyPresetGrantsOneRewardPerPlayedDay() throws Exception {
    LocalDate firstDay = LocalDate.of(2026, 11, 20);
    for (Map.Entry<String, List<String>> preset : PRESETS.entrySet()) {
      for (String file : preset.getValue()) {
        TrackDefinition track = loadPreset(preset.getKey(), file);
        TrackState state = TrackState.EMPTY;
        Map<String, Integer> grantsPerPeriod = new HashMap<>();
        for (int day = 0; day < 45; day++) {
          LocalDate date = firstDay.plusDays(day);
          String label = preset.getKey() + "/" + file + " on " + date;
          List<RewardDay> plan = planOn(track, state, date);
          TrackLogic.GrantResult result = TrackLogic.grant(track, state, date, plan);
          if (!TrackLogic.isActive(track, date) || TrackLogic.isComplete(track, state, date)) {
            assertNull(result, label + " granted a reward outside of the track");
            continue;
          }

          assertNotNull(result, label + " was not granted");
          String periodKey = TrackLogic.periodKey(track, date);
          int dayIndex = expectedDayIndex(track, date, grantsPerPeriod.getOrDefault(periodKey, 0));
          assertEquals(dayIndex, result.dayIndex(), label);
          RewardDay milestone = track.rewards().milestones().get(result.state().streak());
          assertEquals(milestone, result.milestone(), label);
          List<PendingReward> added =
              result.state().pending().subList(state.pending().size(), result.state().pending().size());
          assertEquals(milestone == null ? 1 : 2, added.size(), label + " added " + added);
          assertEquals(
              new PendingReward(periodKey, dayIndex, plan.get(dayIndex).claimableEntries()),
              added.get(0),
              label);
          assertNull(TrackLogic.grant(track, result.state(), date, plan), label + " twice");
          grantsPerPeriod.merge(periodKey, 1, Integer::sum);
          state = result.state();
        }
        assertEquals(
            grantsPerPeriod.values().stream().mapToInt(Integer::intValue).sum(),
            state.totalDays(),
            preset.getKey() + "/" + file);
      }
    }
  }

  @Test
  @DisplayName("Missed advent doors are not caught up and Christmas Day opens no door")
  void missedAdventDoorsAreNotCaughtUp() throws Exception {
    TrackDefinition track = loadPreset("modern", "advent");
    TrackState firstDoor = grantOn(track, TrackState.EMPTY, LocalDate.of(2026, 12, 1)).state();

    LocalDate december6 = LocalDate.of(2026, 12, 6);
    TrackLogic.GrantResult stNicholas = grantOn(track, firstDoor, december6);
    assertEquals(5, stNicholas.dayIndex(), "the door of the date opens, not the next one");
    assertEquals(2, stNicholas.state().pending().size(), "missed doors are not paid out");
    assertNull(grantOn(track, stNicholas.state(), december6), "a missed door opened later");
    assertEquals(
        List.of(
            DayState.CLAIMABLE,
            DayState.MISSED,
            DayState.MISSED,
            DayState.MISSED,
            DayState.MISSED,
            DayState.CLAIMABLE,
            DayState.UPCOMING),
        TrackLogic.dayStates(
                track, stNicholas.state(), december6, planOn(track, stNicholas.state(), december6))
            .subList(0, 7));

    LocalDate december24 = LocalDate.of(2026, 12, 24);
    TrackLogic.GrantResult christmasEve = grantOn(track, stNicholas.state(), december24);
    assertEquals(23, christmasEve.dayIndex());
    assertEquals(3, christmasEve.state().pending().size());

    LocalDate december25 = LocalDate.of(2026, 12, 25);
    assertNull(grantOn(track, christmasEve.state(), december25), "a door opened on Christmas Day");
    assertNull(grantOn(track, stNicholas.state(), december25), "missed doors open after the event");
  }

  @Test
  @DisplayName("The Christmas track grants only on December 25 and 26")
  void christmasTrackGrantsOnlyOnTwoDays() throws Exception {
    for (String preset : List.of("modern", "server")) {
      TrackDefinition track = loadPreset(preset, "christmas");
      TrackState state = TrackState.EMPTY;
      List<LocalDate> grantedDates = new ArrayList<>();
      for (LocalDate date = LocalDate.of(2026, 12, 1);
          date.isBefore(LocalDate.of(2027, 1, 8));
          date = date.plusDays(1)) {
        TrackLogic.GrantResult result = grantOn(track, state, date);
        if (result != null) {
          assertEquals(grantedDates.size(), result.dayIndex(), preset + " on " + date);
          grantedDates.add(date);
          state = result.state();
        }
      }
      assertEquals(
          List.of(LocalDate.of(2026, 12, 25), LocalDate.of(2026, 12, 26)), grantedDates, preset);
      assertEquals(2, state.pending().size(), preset);
    }
  }
}
