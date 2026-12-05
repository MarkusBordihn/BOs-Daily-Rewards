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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import de.markusbordihn.dailyrewards.data.rewards.RewardDay;
import de.markusbordihn.dailyrewards.data.track.DayState;
import de.markusbordihn.dailyrewards.data.track.DisabledPeriod;
import de.markusbordihn.dailyrewards.data.track.MissedDayPolicy;
import de.markusbordihn.dailyrewards.data.track.TrackDefinition;
import de.markusbordihn.dailyrewards.data.track.TrackState;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TrackLogicMultiDayTest {

  private static final Set<Integer> MILESTONE_DAYS = Set.of(7, 14, 31);

  private static String breadDays(int days) {
    return IntStream.rangeClosed(1, days)
        .mapToObj(day -> "\"minecraft:bread*" + day + "\"")
        .collect(Collectors.joining(",", "[", "]"));
  }

  private static TrackDefinition thirtyOneDayTrack(String type) {
    return TrackLogicTest.parse(
        type,
        "{\"type\":\""
            + type
            + "\",\"days\":"
            + breadDays(31)
            + ("streak".equals(type)
                ? ",\"milestones\":{\"7\":\"diamond\",\"14\":\"diamond*2\",\"31\":\"nether_star\"}"
                : "")
            + "}");
  }

  private static TrackLogic.GrantResult grantOn(
      TrackDefinition track, TrackState state, LocalDate date) {
    return TrackLogic.grant(track, state, date, TrackLogic.plan(track, date, 0L));
  }

  private static TrackState playDays(
      TrackDefinition track, TrackState state, LocalDate firstDay, int days) {
    TrackState current = state;
    for (int day = 0; day < days; day++) {
      TrackLogic.GrantResult result = grantOn(track, current, firstDay.plusDays(day));
      assertNotNull(result, "Played day " + firstDay.plusDays(day) + " was not granted");
      current = result.state();
    }
    return current;
  }

  @Test
  @DisplayName("Streak walked from day 1 to 31 grants each day's reward once and fires milestones")
  void streakWalkFromDayOneToThirtyOne() {
    TrackDefinition track = thirtyOneDayTrack("streak");
    LocalDate firstDay = LocalDate.of(2026, 1, 1);
    TrackState state = TrackState.EMPTY;

    for (int day = 1; day <= 31; day++) {
      LocalDate date = firstDay.plusDays(day - 1L);
      TrackLogic.GrantResult result = grantOn(track, state, date);
      assertNotNull(result, "day " + day + " was not granted");
      assertEquals(day - 1, result.dayIndex(), "day " + day + " grants the next reward");
      assertEquals(
          day, result.day().displayEntry().count(), "day " + day + " grants that day's reward");
      state = result.state();
      assertEquals(day, TrackLogic.progress(track, state, date), "progress on day " + day);
      assertEquals(day, state.totalDays(), "played days on day " + day);
      assertEquals(day, state.streak(), "streak count on day " + day);
      assertEquals(
          MILESTONE_DAYS.contains(day),
          result.milestone() != null,
          "milestone on day " + day);
      assertNull(grantOn(track, state, date), "day " + day + " was granted twice");
    }

    LocalDate lastDay = firstDay.plusDays(30);
    assertEquals(31, state.rewardedDays().size());
    assertEquals(0, state.cycles(), "the first round is not over before day 32");
    assertEquals(31 + MILESTONE_DAYS.size(), state.pending().size());
    for (int milestone : MILESTONE_DAYS) {
      assertNotNull(
          TrackLogic.findPending(state, TrackLogic.MILESTONE_PERIOD_PREFIX + milestone, milestone),
          "milestone " + milestone + " is not pending");
    }
    assertEquals(
        Collections.nCopies(31, DayState.CLAIMABLE),
        TrackLogic.dayStates(track, state, lastDay, TrackLogic.plan(track, lastDay, 0L)));
  }

  @Test
  @DisplayName("Day 32 of a streak starts the next round and keeps the unclaimed rewards")
  void streakDayThirtyTwoStartsNextRound() {
    TrackDefinition track = thirtyOneDayTrack("streak");
    LocalDate firstDay = LocalDate.of(2026, 1, 1);
    TrackState completedRound = playDays(track, TrackState.EMPTY, firstDay, 31);

    LocalDate day32 = firstDay.plusDays(31);
    TrackLogic.GrantResult result = grantOn(track, completedRound, day32);

    assertNotNull(result);
    assertEquals(0, result.dayIndex(), "the next round starts with the first reward");
    assertEquals(1, result.state().cycles());
    assertEquals(32, result.state().streak(), "the streak count keeps growing");
    assertNull(result.milestone());
    assertEquals(
        completedRound.pending().size() + 1,
        result.state().pending().size(),
        "rewards of the first round stay claimable");
    assertEquals(
        result.state().pending().size(),
        TrackLogic.expireOldPending(result.state()).pending().size(),
        "keepUnclaimedRewards=false keeps earlier rounds, a streak has no month that ends");
    List<DayState> states =
        TrackLogic.dayStates(track, result.state(), day32, TrackLogic.plan(track, day32, 0L));
    assertEquals(DayState.CLAIMABLE, states.get(0));
    assertEquals(DayState.UPCOMING, states.get(1), "days of the new round start over");
    assertEquals(1, TrackLogic.progress(track, result.state(), day32));
  }

  @Test
  @DisplayName("Day 32 of a monthly track is day 1 of the next month")
  void monthlyDayThirtyTwoIsDayOneOfNextMonth() {
    TrackDefinition track = thirtyOneDayTrack("monthly");
    LocalDate january1 = LocalDate.of(2027, 1, 1);
    TrackState january = playDays(track, TrackState.EMPTY, january1, 31);
    assertEquals(31, TrackLogic.progress(track, january, january1.plusDays(30)));

    LocalDate february1 = LocalDate.of(2027, 2, 1);
    TrackLogic.GrantResult result = grantOn(track, january, february1);

    assertNotNull(result);
    assertEquals(0, result.dayIndex());
    assertEquals("2027-02", result.state().periodKey());
    assertEquals(1, TrackLogic.progress(track, result.state(), february1));
    assertEquals(32, result.state().streak());
    assertEquals(32, result.state().pending().size(), "January rewards stay claimable");
  }

  @Test
  @DisplayName("Day 32 of a completed 31-day once track grants nothing")
  void onceTrackStaysCompleteOnDayThirtyTwo() {
    TrackDefinition track = thirtyOneDayTrack("once");
    LocalDate firstDay = LocalDate.of(2026, 1, 1);
    TrackState completed = playDays(track, TrackState.EMPTY, firstDay, 31);

    LocalDate day32 = firstDay.plusDays(31);
    assertTrue(TrackLogic.isComplete(track, completed, day32));
    assertNull(grantOn(track, completed, day32));
    assertEquals(31, TrackLogic.progress(track, completed, day32));
  }

  @ParameterizedTest(name = "{0} track with missed_days={1}")
  @CsvSource({
    "monthly, keep, 3, 4",
    "monthly, reset, 0, 1",
    "monthly, calendar, 8, 4",
    "streak, keep, 3, 4",
    "streak, reset, 0, 1",
    "streak, calendar, 3, 4"
  })
  @DisplayName("A player back after 5 missed days gets exactly one reward")
  void absentFiveDaysGrantsOneReward(
      String type, String policy, int expectedDayIndex, int expectedProgress) {
    List<String> problems = new ArrayList<>();
    TrackDefinition track =
        TrackDefinition.parse(
            type,
            JsonParser.parseString(
                    "{\"type\":\""
                        + type
                        + "\",\"missed_days\":\""
                        + policy
                        + "\",\"days\":"
                        + breadDays(10)
                        + "}")
                .getAsJsonObject(),
            problems);
    if ("streak".equals(type) && "calendar".equals(policy)) {
      assertEquals(1, problems.size(), "calendar is not supported for streak tracks");
      assertEquals(MissedDayPolicy.KEEP, track.missedDays());
    } else {
      assertTrue(problems.isEmpty(), problems.toString());
    }
    LocalDate march1 = LocalDate.of(2026, 3, 1);
    TrackState beforeAbsence = playDays(track, TrackState.EMPTY, march1, 3);

    LocalDate march9 = LocalDate.of(2026, 3, 9);
    TrackLogic.GrantResult result = grantOn(track, beforeAbsence, march9);

    assertNotNull(result);
    assertEquals(expectedDayIndex, result.dayIndex());
    assertEquals(
        beforeAbsence.pending().size() + 1,
        result.state().pending().size(),
        "missed days are not paid out");
    assertEquals(expectedProgress, TrackLogic.progress(track, result.state(), march9));
    assertEquals(1, result.state().streak(), "the streak count starts again");
    assertEquals(3, result.state().bestStreak());
    assertNull(grantOn(track, result.state(), march9), "a second reward on the same day");
  }

  @Test
  @DisplayName("Missed dates of a monthly calendar track are shown as missed")
  void monthlyCalendarMarksTheFiveMissedDates() {
    TrackDefinition track =
        TrackLogicTest.parse(
            "monthly",
            "{\"type\":\"monthly\",\"missed_days\":\"calendar\",\"days\":" + breadDays(10) + "}");
    LocalDate march1 = LocalDate.of(2026, 3, 1);
    TrackState beforeAbsence = playDays(track, TrackState.EMPTY, march1, 3);
    LocalDate march9 = LocalDate.of(2026, 3, 9);
    TrackState state = grantOn(track, beforeAbsence, march9).state();

    List<DayState> states =
        TrackLogic.dayStates(track, state, march9, TrackLogic.plan(track, march9, 0L));
    assertEquals(
        List.of(
            DayState.CLAIMABLE,
            DayState.CLAIMABLE,
            DayState.CLAIMABLE,
            DayState.MISSED,
            DayState.MISSED,
            DayState.MISSED,
            DayState.MISSED,
            DayState.MISSED,
            DayState.CLAIMABLE,
            DayState.UPCOMING),
        states.subList(0, 10));
  }

  @Test
  @DisplayName("Unclaimed rewards of several days pile up across the month boundary")
  void unclaimedRewardsPileUpAcrossMonthBoundary() {
    TrackDefinition track =
        TrackLogicTest.parse(
            "monthly", "{\"type\":\"monthly\",\"days\":[\"bread\"],\"fill\":{\"mode\":\"repeat\"}}");
    TrackState state = playDays(track, TrackState.EMPTY, LocalDate.of(2026, 3, 29), 5);

    assertEquals(5, state.pending().size(), "no reward of the five days is lost");
    for (int day = 0; day < 3; day++) {
      assertNotNull(TrackLogic.findPending(state, "2026-03", day), "March day " + (day + 1));
    }
    for (int day = 0; day < 2; day++) {
      assertNotNull(TrackLogic.findPending(state, "2026-04", day), "April day " + (day + 1));
    }
    LocalDate april2 = LocalDate.of(2026, 4, 2);
    List<DayState> aprilStates =
        TrackLogic.dayStates(track, state, april2, TrackLogic.plan(track, april2, 0L));
    assertEquals(DayState.CLAIMABLE, aprilStates.get(0));
    assertEquals(DayState.CLAIMABLE, aprilStates.get(1));

    TrackState expired = TrackLogic.expireOldPending(state);
    assertEquals(
        2, expired.pending().size(), "keepUnclaimedRewards=false drops the ended month only");
    assertTrue(expired.pending().stream().allMatch(reward -> reward.period().equals("2026-04")));
  }

  @Test
  @DisplayName("keepUnclaimedRewards=false keeps the running month's rewards after a reset")
  void expiryKeepsRunningMonthAfterReset() {
    TrackDefinition track =
        TrackLogicTest.parse(
            "monthly",
            "{\"type\":\"monthly\",\"missed_days\":\"reset\",\"days\":[\"bread\"],"
                + "\"fill\":{\"mode\":\"repeat\"}}");
    TrackState beforeReset = playDays(track, TrackState.EMPTY, LocalDate.of(2026, 3, 1), 2);
    TrackState afterReset = grantOn(track, beforeReset, LocalDate.of(2026, 3, 5)).state();
    assertEquals(3, afterReset.pending().size());

    assertEquals(
        3,
        TrackLogic.expireOldPending(afterReset).pending().size(),
        "March has not ended, its unclaimed rewards must stay");
  }

  @Test
  @DisplayName("skip_day and lock_day give no reward but count as played days of the streak")
  void skipAndLockDaysCountWithoutReward() {
    TrackDefinition track =
        TrackLogicTest.parse(
            "streak",
            "{\"type\":\"streak\",\"days\":[\"bread\",\"skip_day\",\"lock_day\",\"diamond\"]}");
    LocalDate firstDay = LocalDate.of(2026, 6, 1);
    List<RewardDay> plan = TrackLogic.plan(track, firstDay, 0L);
    assertEquals(
        List.of(DayState.TODAY, DayState.SKIP, DayState.LOCKED, DayState.UPCOMING),
        TrackLogic.dayStates(track, TrackState.EMPTY, firstDay, plan));

    TrackState state = TrackState.EMPTY;
    int[] expectedPending = {1, 1, 1, 2};
    for (int day = 0; day < 4; day++) {
      TrackLogic.GrantResult result = grantOn(track, state, firstDay.plusDays(day));
      assertNotNull(result, "day " + (day + 1) + " was not granted");
      assertEquals(day, result.dayIndex());
      state = result.state();
      assertEquals(day + 1, state.streak(), "streak after day " + (day + 1));
      assertEquals(
          expectedPending[day], state.pending().size(), "pending after day " + (day + 1));
    }

    LocalDate lastDay = firstDay.plusDays(3);
    assertEquals(
        List.of(DayState.CLAIMABLE, DayState.SKIPPED, DayState.UNLOCKED, DayState.CLAIMABLE),
        TrackLogic.dayStates(track, state, lastDay, plan));
  }

  @Test
  @DisplayName("A 5 day streak starts round 2 on day 6 and ends it on day 10")
  void fiveDayStreakOnDaySixAndDayTen() {
    TrackDefinition track =
        TrackLogicTest.parse(
            "streak",
            "{\"type\":\"streak\",\"days\":" + breadDays(5) + ",\"milestones\":{\"10\":\"diamond\"}}");
    LocalDate firstDay = LocalDate.of(2026, 4, 1);
    TrackState firstRound = playDays(track, TrackState.EMPTY, firstDay, 5);

    TrackLogic.GrantResult day6 = grantOn(track, firstRound, firstDay.plusDays(5));
    assertEquals(0, day6.dayIndex(), "day 6 starts round 2 with the first reward");
    assertEquals(1, day6.state().cycles());
    assertEquals(6, day6.state().streak());
    assertEquals(6, day6.state().pending().size(), "rewards of round 1 stay claimable");

    TrackState day9 = playDays(track, day6.state(), firstDay.plusDays(6), 3);
    TrackLogic.GrantResult day10 = grantOn(track, day9, firstDay.plusDays(9));
    assertEquals(4, day10.dayIndex(), "day 10 is the last day of round 2");
    assertEquals(1, day10.state().cycles());
    assertEquals(10, day10.state().streak());
    assertNotNull(day10.milestone(), "milestones count the whole streak, not the round");
    assertEquals(
        Collections.nCopies(5, DayState.CLAIMABLE),
        TrackLogic.dayStates(
            track, day10.state(), firstDay.plusDays(9), TrackLogic.plan(track, firstDay, 0L)));

    TrackLogic.GrantResult day11 = grantOn(track, day10.state(), firstDay.plusDays(10));
    assertEquals(0, day11.dayIndex());
    assertEquals(2, day11.state().cycles());
  }

  @Test
  @DisplayName("A weekly track starts the new week at the reset hour on Monday")
  void weeklyTrackStartsAtResetHourOnMonday() {
    TrackDefinition track =
        TrackLogicTest.parse("weekly", "{\"type\":\"weekly\",\"days\":" + breadDays(7) + "}");
    TrackState fullWeek = playDays(track, TrackState.EMPTY, LocalDate.of(2026, 3, 2), 7);
    assertEquals("2026-W10", fullWeek.periodKey());
    Instant sundayEvening = Instant.parse("2026-03-08T23:59:59Z");
    Instant mondayBeforeSix = Instant.parse("2026-03-09T05:59:59Z");
    Instant mondayAtSix = Instant.parse("2026-03-09T06:00:00Z");

    RewardClock defaultClock = new RewardClock(ZoneOffset.UTC, 0);
    assertNull(grantOn(track, fullWeek, defaultClock.today(sundayEvening)), "Sunday 23:59");
    TrackLogic.GrantResult defaultMonday =
        grantOn(track, fullWeek, defaultClock.today(mondayBeforeSix));
    assertNotNull(defaultMonday, "with resetHour=0 Monday 05:59 belongs to the new week");
    assertEquals(0, defaultMonday.dayIndex());
    assertEquals("2026-W11", defaultMonday.state().periodKey());

    RewardClock sixOClock = new RewardClock(ZoneOffset.UTC, 6);
    assertNull(
        grantOn(track, fullWeek, sixOClock.today(mondayBeforeSix)),
        "with resetHour=6 Monday 05:59 still belongs to Sunday");
    TrackLogic.GrantResult sixOClockMonday =
        grantOn(track, fullWeek, sixOClock.today(mondayAtSix));
    assertNotNull(sixOClockMonday, "with resetHour=6 Monday 06:00 starts the new week");
    assertEquals(0, sixOClockMonday.dayIndex());
    assertEquals("2026-W11", sixOClockMonday.state().periodKey());
  }

  @Test
  @DisplayName("A week across the new year stays one week of a weekly track")
  void weeklyTrackWeekAcrossYearBoundary() {
    TrackDefinition track =
        TrackLogicTest.parse("weekly", "{\"type\":\"weekly\",\"days\":" + breadDays(7) + "}");
    TrackState weekOverNewYear = playDays(track, TrackState.EMPTY, LocalDate.of(2026, 12, 28), 7);

    assertEquals("2026-W53", weekOverNewYear.periodKey());
    assertEquals(List.of(0, 1, 2, 3, 4, 5, 6), weekOverNewYear.rewardedDays());
    assertTrue(
        weekOverNewYear.pending().stream()
            .allMatch(pendingReward -> pendingReward.period().equals("2026-W53")),
        "January 1 to 3 belong to the week of December 28");
    TrackLogic.GrantResult nextWeek =
        grantOn(track, weekOverNewYear, LocalDate.of(2027, 1, 4));
    assertEquals(0, nextWeek.dayIndex());
    assertEquals("2027-W01", nextWeek.state().periodKey());
  }

  @Test
  @DisplayName("A reset track disabled for two days keeps its progress")
  void disabledResetTrackKeepsProgress() {
    TrackDefinition track =
        TrackLogicTest.parse(
            "streak",
            "{\"type\":\"streak\",\"missed_days\":\"reset\",\"days\":" + breadDays(7) + "}");
    LocalDate firstDay = LocalDate.of(2026, 3, 1);
    TrackState beforeDisable = playDays(track, TrackState.EMPTY, firstDay, 3);
    List<DisabledPeriod> disabledPeriods =
        TrackLogic.recordEnabledState(List.of(), false, firstDay.plusDays(3));
    TrackDefinition disabled = track.withEnabled(false).withDisabledPeriods(disabledPeriods);
    for (int day = 3; day < 5; day++) {
      assertNull(grantOn(disabled, beforeDisable, firstDay.plusDays(day)));
      assertEquals(3, TrackLogic.progress(disabled, beforeDisable, firstDay.plusDays(day)));
    }

    LocalDate enabledOn = firstDay.plusDays(5);
    TrackDefinition enabled =
        track.withDisabledPeriods(TrackLogic.recordEnabledState(disabledPeriods, true, enabledOn));
    TrackLogic.GrantResult result = grantOn(enabled, beforeDisable, enabledOn);
    assertEquals(3, result.dayIndex(), "the enabled track continues with day 4");
    assertEquals(4, TrackLogic.progress(enabled, result.state(), enabledOn));
    assertEquals(4, result.state().streak(), "disabled days do not end the streak");
    assertEquals(4, result.state().pending().size(), "disabled days are not paid out");

    TrackState missedBeforeDisable = playDays(track, TrackState.EMPTY, firstDay, 2);
    assertEquals(
        0,
        grantOn(enabled, missedBeforeDisable, enabledOn).dayIndex(),
        "a day missed before the track was disabled still resets");
  }

  @Test
  @DisplayName("A calendar track gives no reward for the dates it was disabled")
  void disabledCalendarTrackSkipsDisabledDates() {
    TrackDefinition track =
        TrackLogicTest.parse(
            "monthly",
            "{\"type\":\"monthly\",\"missed_days\":\"calendar\",\"days\":"
                + breadDays(10)
                + "}");
    LocalDate march1 = LocalDate.of(2026, 3, 1);
    TrackState beforeDisable = playDays(track, TrackState.EMPTY, march1, 3);
    List<DisabledPeriod> disabledPeriods =
        TrackLogic.recordEnabledState(
            TrackLogic.recordEnabledState(List.of(), false, march1.plusDays(3)),
            true,
            march1.plusDays(5));

    TrackLogic.GrantResult result =
        grantOn(track.withDisabledPeriods(disabledPeriods), beforeDisable, march1.plusDays(5));
    assertEquals(5, result.dayIndex(), "March 6 grants the reward of March 6");
    assertEquals(4, result.state().pending().size(), "March 4 and 5 are not paid out later");
    assertEquals(4, result.state().streak());
  }
}
