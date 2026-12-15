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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import de.markusbordihn.dailyrewards.data.rewards.RewardDay;
import de.markusbordihn.dailyrewards.data.rewards.RewardRarity;
import de.markusbordihn.dailyrewards.data.track.DayState;
import de.markusbordihn.dailyrewards.data.track.MissedDayPolicy;
import de.markusbordihn.dailyrewards.data.track.ScreenStyle;
import de.markusbordihn.dailyrewards.data.track.TrackDefinition;
import de.markusbordihn.dailyrewards.data.track.TrackState;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class TrackLogicTest {

  static TrackDefinition parse(String id, String json) {
    List<String> problems = new ArrayList<>();
    TrackDefinition track =
        TrackDefinition.parse(id, JsonParser.parseString(json).getAsJsonObject(), problems);
    assertTrue(problems.isEmpty(), "Unexpected problems: " + problems);
    return track;
  }

  private static TrackDefinition streak(String policy) {
    return parse(
        "streak",
        "{\"type\":\"streak\",\"missed_days\":\""
            + policy
            + "\",\"days\":[\"bread*1\",\"bread*2\",\"bread*3\",\"diamond\"]}");
  }

  @Test
  void monthlyKeepProgressLikeClassicDailyRewards() {
    TrackDefinition track =
        parse(
            "default",
            "{\"type\":\"monthly\",\"months\":{\"september\":[\"apple\",\"bread\",\"cake\"]}}");
    LocalDate day1 = LocalDate.of(2026, 9, 1);
    List<RewardDay> plan = TrackLogic.plan(track, day1, 1L);
    assertEquals(30, plan.size());
    assertEquals("minecraft:apple", plan.get(0).displayEntry().id());
    assertTrue(plan.get(5).isEmpty(), "no fill -> empty days");

    TrackLogic.GrantResult first = TrackLogic.grant(track, TrackState.EMPTY, day1, plan);
    assertEquals(0, first.dayIndex());
    assertNull(TrackLogic.grant(track, first.state(), day1, plan), "only one reward per day");
    TrackLogic.GrantResult second =
        TrackLogic.grant(track, first.state(), LocalDate.of(2026, 9, 5), plan);
    assertEquals(1, second.dayIndex(), "missed days keep the progress");
    assertEquals(2, second.state().pending().size());
    assertEquals(1, second.state().streak(), "streak restarted after gap");
  }

  @Test
  void monthlyRolloverStartsWithFirstReward() {
    TrackDefinition track =
        parse("default", "{\"type\":\"monthly\",\"days\":[\"apple\",\"bread\"]}");
    LocalDate lastOfMonth = LocalDate.of(2026, 9, 30);
    TrackState state =
        TrackLogic.grant(
                track, TrackState.EMPTY, lastOfMonth, TrackLogic.plan(track, lastOfMonth, 0))
            .state();
    LocalDate firstOfNext = LocalDate.of(2026, 10, 1);
    TrackLogic.GrantResult result =
        TrackLogic.grant(track, state, firstOfNext, TrackLogic.plan(track, firstOfNext, 0));
    assertEquals(0, result.dayIndex());
    assertEquals("2026-10", result.state().periodKey());
    assertEquals(2, result.state().streak(), "streak continues across months");
    assertEquals(2, result.state().pending().size(), "September reward is still pending");
    assertEquals(1, TrackLogic.expireOldPending(result.state()).pending().size());
  }

  @Test
  void rolloverKeepsStoredStateUnchanged() {
    TrackDefinition track =
        parse("default", "{\"type\":\"monthly\",\"days\":[\"apple\",\"bread\"]}");
    LocalDate date = LocalDate.of(2026, 9, 30);
    TrackState state =
        TrackLogic.grant(track, TrackState.EMPTY, date, TrackLogic.plan(track, date, 0)).state();
    TrackState rolledOver = TrackLogic.rollover(track, state, date.plusDays(1));
    assertEquals("2026-10", rolledOver.periodKey());
    assertTrue(rolledOver.rewardedDays().isEmpty());
    assertEquals("2026-09", state.periodKey());
    assertEquals(List.of(0), state.rewardedDays());
    assertSame(state, TrackLogic.rollover(track, state, date));
  }

  @Test
  void streakResetOnMissedDay() {
    TrackDefinition track = streak("reset");
    LocalDate start = LocalDate.of(2026, 1, 1);
    List<RewardDay> plan = TrackLogic.plan(track, start, 0);
    assertEquals(4, plan.size());
    TrackState state = TrackLogic.grant(track, TrackState.EMPTY, start, plan).state();
    state = TrackLogic.grant(track, state, start.plusDays(1), plan).state();
    assertEquals(2, state.streak());

    LocalDate afterGap = start.plusDays(3);
    assertEquals(0, TrackLogic.progress(track, state, afterGap));
    assertEquals(DayState.TODAY, TrackLogic.dayStates(track, state, afterGap, plan).get(0));
    TrackLogic.GrantResult result = TrackLogic.grant(track, state, afterGap, plan);
    assertEquals(0, result.dayIndex());
    assertEquals(1, result.state().streak());
    assertEquals(2, result.state().bestStreak());
    assertEquals(3, result.state().pending().size(), "rewards before the reset are kept");
    assertEquals(
        1,
        result.state().pending().stream()
            .filter(pendingReward -> pendingReward.period().equals("streak"))
            .count(),
        "rewards before the reset are detached from day slots");
  }

  @Test
  void streakCyclesRepeat() {
    TrackDefinition track = streak("keep");
    LocalDate date = LocalDate.of(2026, 3, 1);
    List<RewardDay> plan = TrackLogic.plan(track, date, 0);
    TrackState state = TrackState.EMPTY;
    for (int day = 0; day < 4; day++) {
      TrackLogic.GrantResult result = TrackLogic.grant(track, state, date.plusDays(day), plan);
      assertEquals(day, result.dayIndex());
      state = result.state();
    }
    LocalDate fifth = date.plusDays(4);
    List<DayState> states = TrackLogic.dayStates(track, state, fifth, plan);
    assertEquals(DayState.TODAY, states.get(0));
    assertEquals(DayState.UPCOMING, states.get(3));
    TrackLogic.GrantResult result = TrackLogic.grant(track, state, fifth, plan);
    assertEquals(0, result.dayIndex());
    assertEquals(1, result.state().cycles());
    assertEquals(5, result.state().streak());
    assertEquals(
        DayState.CLAIMABLE, TrackLogic.dayStates(track, result.state(), fifth, plan).get(0));
  }

  @Test
  void calendarPolicyMarksMissedDays() {
    TrackDefinition track =
        parse(
            "advent",
            "{\"type\":\"event\",\"start\":\"12-01\",\"end\":\"12-24\",\"days\":[\"apple\"],\"fill\":{\"mode\":\"repeat\"}}");
    assertEquals(MissedDayPolicy.CALENDAR, track.missedDays());
    LocalDate december5 = LocalDate.of(2026, 12, 5);
    assertTrue(TrackLogic.isActive(track, december5));
    assertTrue(!TrackLogic.isActive(track, LocalDate.of(2026, 12, 25)));
    List<RewardDay> plan = TrackLogic.plan(track, december5, 0);
    assertEquals(24, plan.size());
    TrackLogic.GrantResult result = TrackLogic.grant(track, TrackState.EMPTY, december5, plan);
    assertEquals(4, result.dayIndex());
    TrackState state = result.state();
    List<DayState> states = TrackLogic.dayStates(track, state, december5.plusDays(1), plan);
    assertEquals(DayState.MISSED, states.get(0));
    assertEquals(DayState.CLAIMABLE, states.get(4));
    assertEquals(DayState.TODAY, states.get(5));
    assertEquals(DayState.UPCOMING, states.get(6));
  }

  @Test
  void eventWindowCrossingNewYear() {
    EventWindow window = EventWindow.parse("12-20", "01-06");
    assertTrue(window.contains(LocalDate.of(2027, 1, 3)));
    assertEquals(LocalDate.of(2026, 12, 20), window.getStartDate(LocalDate.of(2027, 1, 3)));
    assertEquals(LocalDate.of(2027, 1, 6), window.getEndDate(LocalDate.of(2027, 1, 3)));
    assertTrue(!window.contains(LocalDate.of(2027, 1, 7)));
  }

  @Test
  void randomFillIsDeterministicAndAvoidsRareDuplicates() {
    TrackDefinition track =
        parse(
            "default",
            "{\"type\":\"monthly\",\"shuffle\":true,\"fill\":{\"mode\":\"random\",\"normal\":[\"bread\",\"apple\"],"
                + "\"rare\":[\"diamond\"],\"rare_chance\":1}}");
    LocalDate date = LocalDate.of(2026, 2, 10);
    List<RewardDay> first = TrackLogic.plan(track, date, 42L);
    List<RewardDay> second = TrackLogic.plan(track, date, 42L);
    assertEquals(first, second);
    assertEquals(28, first.size());
    long diamonds =
        first.stream()
            .filter(day -> day.displayEntry().id().equals("minecraft:diamond"))
            .count();
    assertEquals(1, diamonds);
  }

  @Test
  void weightedFillUnlocksPoolsByPlayedDays() {
    TrackDefinition track =
        parse(
            "default",
            "{\"type\":\"monthly\",\"fill\":{\"mode\":\"weighted\",\"pools\":{"
                + "\"common\":[\"bread\"],\"legendary\":[\"nether_star\"]},"
                + "\"weights\":{\"common\":1,\"legendary\":1}}}");
    LocalDate date = LocalDate.of(2026, 3, 1);
    List<RewardDay> locked = TrackLogic.plan(track, date, 7L, 179);
    assertTrue(
        locked.stream()
            .allMatch(day -> day.displayEntry().rarity() == RewardRarity.COMMON));
    assertTrue(locked.stream().noneMatch(RewardDay::isEmpty));

    List<RewardDay> unlocked = TrackLogic.plan(track, date, 7L, 180);
    assertEquals(unlocked, TrackLogic.plan(track, date, 7L, 180));
    assertTrue(
        unlocked.stream()
            .anyMatch(
                day ->
                    day.displayEntry().id().equals("minecraft:nether_star")
                        && day.displayEntry().rarity() == RewardRarity.LEGENDARY));
  }

  @Test
  void weightedFillWithoutUnlockedPoolsStaysEmpty() {
    TrackDefinition track =
        parse(
            "default",
            "{\"type\":\"weekly\",\"fill\":{\"mode\":\"weighted\","
                + "\"pools\":{\"epic\":[\"diamond\"]}}}");
    List<RewardDay> plan = TrackLogic.plan(track, LocalDate.of(2026, 3, 2), 1L, 0);
    assertTrue(plan.stream().allMatch(RewardDay::isEmpty));
  }

  @Test
  void unlockedDaysStayStableWithinPeriod() {
    TrackDefinition track = parse("default", "{\"type\":\"monthly\",\"days\":[\"apple\"]}");
    LocalDate date = LocalDate.of(2026, 4, 1);
    TrackState state = TrackState.EMPTY.withPeriodKey("2026-03").withTotalDays(40);
    assertEquals(40, TrackLogic.unlockedDays(track, state, date));

    TrackState granted =
        TrackLogic.grant(track, state, date, TrackLogic.plan(track, date, 0L)).state();
    assertEquals(41, granted.totalDays());
    assertEquals(40, TrackLogic.unlockedDays(track, granted, date.plusDays(1)));
    assertEquals(41, TrackLogic.unlockedDays(track, granted, LocalDate.of(2026, 5, 1)));
  }

  @Test
  void onceTrackEndsAfterLastDay() {
    TrackDefinition track =
        parse(
            "welcome",
            "{\"type\":\"once\",\"missed_days\":\"reset\",\"days\":[\"apple\",\"bread\"]}");
    LocalDate start = LocalDate.of(2026, 1, 1);
    List<RewardDay> plan = TrackLogic.plan(track, start, 0);
    assertEquals(2, plan.size());
    TrackState state = TrackLogic.grant(track, TrackState.EMPTY, start, plan).state();
    state = TrackLogic.grant(track, state, start.plusDays(1), plan).state();
    assertTrue(TrackLogic.isComplete(track, state, start.plusDays(1)));

    LocalDate afterGap = start.plusMonths(2);
    TrackState rolledOver = TrackLogic.rollover(track, state, afterGap);
    assertSame(state, rolledOver);
    assertEquals(-1, TrackLogic.nextIndex(track, state, afterGap), "no reset after completion");
    assertNull(TrackLogic.grant(track, state, afterGap, plan));
    assertEquals(2, TrackLogic.progress(track, state, afterGap));
    assertEquals(
        List.of(DayState.CLAIMABLE, DayState.CLAIMABLE),
        TrackLogic.dayStates(track, state, afterGap, plan));
    assertFalse(TrackLogic.isHiddenAsCompleted(track, state, afterGap), "rewards still pending");
    assertTrue(TrackLogic.isHiddenAsCompleted(track, state.withPending(List.of()), afterGap));
  }

  @Test
  void completedOnceTrackStaysVisibleUntilTheNextDay() {
    TrackDefinition track = parse("welcome", "{\"type\":\"once\",\"days\":[\"apple\"]}");
    LocalDate date = LocalDate.of(2026, 1, 1);
    TrackState claimed =
        TrackLogic.grant(track, TrackState.EMPTY, date, TrackLogic.plan(track, date, 0))
            .state()
            .withPending(List.of());
    assertFalse(TrackLogic.isHiddenAsCompleted(track, claimed, date), "jumps away after claim");
    assertTrue(TrackLogic.isHiddenAsCompleted(track, claimed, date.plusDays(1)));
  }

  @Test
  void resetTimeShiftMovesFutureRewardDateToToday() {
    TrackState shifted = TrackState.EMPTY.withLastRewardDate("2026-05-09");
    TrackState corrected =
        TrackLogic.withLastRewardDateCappedAt(shifted, LocalDate.of(2026, 5, 2));
    assertEquals("2026-05-02", corrected.lastRewardDate());

    TrackState past = TrackState.EMPTY.withLastRewardDate("2026-05-01");
    assertEquals(past, TrackLogic.withLastRewardDateCappedAt(past, LocalDate.of(2026, 5, 2)));
  }

  @Test
  void onceTrackKeepsShowingCompletedWhenConfigured() {
    TrackDefinition track =
        parse(
            "welcome", "{\"type\":\"once\",\"hide_completed\":false,\"days\":[\"apple\"]}");
    LocalDate date = LocalDate.of(2026, 1, 1);
    TrackState state =
        TrackLogic.grant(track, TrackState.EMPTY, date, TrackLogic.plan(track, date, 0))
            .state()
            .withPending(List.of());
    assertTrue(TrackLogic.isComplete(track, state, date.plusDays(1)));
    assertFalse(TrackLogic.isHiddenAsCompleted(track, state, date.plusDays(1)));
  }

  @Test
  void onceTrackReportsUnsupportedSettings() {
    List<String> problems = new ArrayList<>();
    TrackDefinition track =
        TrackDefinition.parse(
            "welcome",
            JsonParser.parseString(
                    "{\"type\":\"once\",\"missed_days\":\"calendar\",\"days\":[\"apple\"],"
                        + "\"milestones\":{\"7\":\"diamond\"}}")
                .getAsJsonObject(),
            problems);
    assertEquals(2, problems.size(), problems.toString());
    assertEquals(MissedDayPolicy.KEEP, track.missedDays());
    assertTrue(track.rewards().milestones().isEmpty());
    assertEquals(ScreenStyle.BANNER, track.display().screen());
  }

  @Test
  void milestoneRewardsArePending() {
    TrackDefinition track =
        parse(
            "streak",
            "{\"type\":\"streak\",\"days\":[\"bread\"],\"milestones\":{\"2\":[\"diamond*2\"]}}");
    LocalDate date = LocalDate.of(2026, 5, 1);
    List<RewardDay> plan = TrackLogic.plan(track, date, 0);
    TrackState state = TrackLogic.grant(track, TrackState.EMPTY, date, plan).state();
    TrackLogic.GrantResult result = TrackLogic.grant(track, state, date.plusDays(1), plan);
    assertTrue(result.milestone() != null);
    assertEquals(3, result.state().pending().size());
  }

  @Test
  void invalidRewardsAreReportedButDoNotBreakTheTrack() {
    List<String> problems = new ArrayList<>();
    TrackDefinition track =
        TrackDefinition.parse(
            "broken",
            JsonParser.parseString(
                    "{\"type\":\"weekly\",\"days\":[\"apple\",\"bad item!\",\"bread\"]}")
                .getAsJsonObject(),
            problems);
    assertEquals(1, problems.size());
    assertEquals(3, track.rewards().days().size());
    assertTrue(track.rewards().days().get(1).isEmpty());
  }

  @Test
  void adventEndsOnChristmasEveAndStartsAgainNextYear() {
    TrackDefinition track =
        parse(
            "advent",
            "{\"type\":\"event\",\"start\":\"12-01\",\"end\":\"12-24\",\"days\":[\"apple\"],\"fill\":{\"mode\":\"repeat\"}}");
    LocalDate december24 = LocalDate.of(2026, 12, 24);
    TrackLogic.GrantResult lastDoor =
        TrackLogic.grant(
            track, TrackState.EMPTY, december24, TrackLogic.plan(track, december24, 0));
    assertEquals(23, lastDoor.dayIndex());
    assertEquals("event-2026-12-01", lastDoor.state().periodKey());

    LocalDate december25 = december24.plusDays(1);
    assertFalse(TrackLogic.isActive(track, december25));
    assertEquals(-1, TrackLogic.nextIndex(track, lastDoor.state(), december25));

    LocalDate nextAdvent = LocalDate.of(2027, 12, 1);
    TrackState nextYear = TrackLogic.rollover(track, lastDoor.state(), nextAdvent);
    assertEquals("event-2027-12-01", nextYear.periodKey());
    assertTrue(nextYear.rewardedDays().isEmpty());
    TrackLogic.GrantResult firstDoor =
        TrackLogic.grant(track, nextYear, nextAdvent, TrackLogic.plan(track, nextAdvent, 0));
    assertEquals(0, firstDoor.dayIndex());
  }

  @Test
  void fixedDateEventDoesNotRepeat() {
    TrackDefinition track =
        parse(
            "launch",
            "{\"type\":\"event\",\"start\":\"2026-12-01\",\"end\":\"2026-12-03\",\"days\":[\"apple\",\"bread\",\"cake\"]}");
    assertTrue(TrackLogic.isActive(track, LocalDate.of(2026, 12, 2)));
    assertFalse(TrackLogic.isActive(track, LocalDate.of(2026, 12, 4)));
    assertFalse(TrackLogic.isActive(track, LocalDate.of(2027, 12, 2)));
  }

  @Test
  void dayWithSeveralRewardsGrantsAllOfThem() {
    TrackDefinition track =
        parse(
            "nicholas",
            "{\"type\":\"event\",\"start\":\"12-06\",\"end\":\"12-06\",\"days\":[[\"leather_boots\",\"cookie*12\",\"gold_ingot*4\"]]}");
    LocalDate december6 = LocalDate.of(2026, 12, 6);
    TrackLogic.GrantResult result =
        TrackLogic.grant(track, TrackState.EMPTY, december6, TrackLogic.plan(track, december6, 0));
    assertEquals(0, result.dayIndex());
    assertEquals(1, result.state().pending().size());
    assertEquals(3, result.state().pending().get(0).entries().size());
  }

  @Test
  void weeklyTrackStartsOverOnMonday() {
    TrackDefinition track =
        parse(
            "weekly",
            "{\"type\":\"weekly\",\"days\":[\"apple\",\"bread\",\"cake\",\"carrot\",\"cookie\",\"melon_slice\",\"diamond\"]}");
    LocalDate saturday = LocalDate.of(2026, 12, 26);
    TrackState saturdayState =
        TrackLogic.grant(track, TrackState.EMPTY, saturday, TrackLogic.plan(track, saturday, 0))
            .state();
    LocalDate sunday = saturday.plusDays(1);
    TrackLogic.GrantResult sundayResult =
        TrackLogic.grant(track, saturdayState, sunday, TrackLogic.plan(track, sunday, 0));
    assertEquals(1, sundayResult.dayIndex());
    assertEquals("2026-W52", sundayResult.state().periodKey());

    LocalDate monday = sunday.plusDays(1);
    TrackLogic.GrantResult mondayResult =
        TrackLogic.grant(track, sundayResult.state(), monday, TrackLogic.plan(track, monday, 0));
    assertEquals(0, mondayResult.dayIndex());
    assertEquals("2026-W53", mondayResult.state().periodKey());
    assertEquals("2026-W53", TrackLogic.periodKey(track, LocalDate.of(2027, 1, 3)));
    assertEquals("2027-W01", TrackLogic.periodKey(track, LocalDate.of(2027, 1, 4)));
  }
}
