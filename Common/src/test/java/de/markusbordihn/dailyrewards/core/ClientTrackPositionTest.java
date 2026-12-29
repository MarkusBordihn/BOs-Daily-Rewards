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

import de.markusbordihn.dailyrewards.client.ClientRewardData;
import de.markusbordihn.dailyrewards.data.rewards.RewardDay;
import de.markusbordihn.dailyrewards.data.rewards.RewardRarity;
import de.markusbordihn.dailyrewards.data.track.DayState;
import de.markusbordihn.dailyrewards.data.track.ScreenStyle;
import de.markusbordihn.dailyrewards.data.track.TrackDefinition;
import de.markusbordihn.dailyrewards.data.track.TrackState;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ClientTrackPositionTest {

  private static final LocalDate NOVEMBER_2 = LocalDate.of(2026, 11, 2);
  private static final LocalDate NOVEMBER_4 = LocalDate.of(2026, 11, 4);
  private static final LocalDate NOVEMBER_5 = LocalDate.of(2026, 11, 5);
  private static final LocalDate NOVEMBER_6 = LocalDate.of(2026, 11, 6);

  private static TrackDefinition track(String type, String options) {
    return TrackLogicTest.parse(
        type,
        "{\"type\":\""
            + type
            + "\","
            + options
            + "\"days\":[\"apple\"],\"fill\":{\"mode\":\"repeat\"}}");
  }

  private static TrackState playOn(TrackDefinition track, LocalDate... dates) {
    TrackState state = TrackState.EMPTY;
    for (LocalDate date : dates) {
      state = TrackLogic.grant(track, state, date, TrackLogic.plan(track, date, 0L)).state();
    }
    return state.withPending(List.of());
  }

  private static ClientRewardData.Track clientTrack(
      TrackDefinition track, TrackState state, LocalDate today) {
    List<RewardDay> plan = TrackLogic.plan(track, today, 0L);
    List<DayState> dayStates = TrackLogic.dayStates(track, state, today, plan);
    List<ClientRewardData.Day> days = new ArrayList<>();
    for (int index = 0; index < dayStates.size(); index++) {
      days.add(
          new ClientRewardData.Day(
              index,
              dayStates.get(index),
              null,
              List.of(),
              RewardRarity.COMMON,
              0,
              false,
              false,
              false));
    }
    return new ClientRewardData.Track(
        track.id(),
        null,
        null,
        track.type(),
        ScreenStyle.CALENDAR,
        "",
        "",
        false,
        track.missedDays(),
        TrackLogic.progress(track, state, today),
        plan.size(),
        state.streak(),
        state.bestStreak(),
        state.totalDays(),
        state.cycles(),
        TrackLogic.calendarIndex(track, today),
        today.getYear(),
        today.getMonthValue(),
        today.getDayOfMonth(),
        -1,
        0,
        "",
        "",
        days);
  }

  @Test
  @DisplayName("Event doors count the days from today after a missed door")
  void eventCountsFromTodayAfterMissedDay() {
    TrackDefinition launchWeek =
        track("event", "\"start\":\"2026-11-02\",\"end\":\"2026-11-08\",");
    TrackState state = playOn(launchWeek, NOVEMBER_2, NOVEMBER_4, NOVEMBER_5, NOVEMBER_6);

    ClientRewardData.Track claimedToday = clientTrack(launchWeek, state, NOVEMBER_6);

    assertEquals(4, claimedToday.progress());
    assertEquals(4, claimedToday.getCurrentDayIndex());
    assertEquals(5, claimedToday.getNextDayIndex());
    assertEquals(1, claimedToday.getDaysUntil(5));
    assertEquals(2, claimedToday.getDaysUntil(6));
  }

  @ParameterizedTest(name = "reward of today granted: {0}")
  @ValueSource(booleans = {false, true})
  @DisplayName("Monthly calendar tracks stay on the day of the month after missed days")
  void monthlyCalendarStaysOnDayOfMonth(boolean grantedToday) {
    TrackDefinition monthly = track("monthly", "\"missed_days\":\"calendar\",");
    LocalDate november20 = LocalDate.of(2026, 11, 20);
    TrackState state =
        grantedToday ? playOn(monthly, NOVEMBER_2, november20) : playOn(monthly, NOVEMBER_2);

    ClientRewardData.Track today = clientTrack(monthly, state, november20);

    assertEquals(19, today.getCurrentDayIndex());
    assertEquals(grantedToday ? 20 : 19, today.getNextDayIndex());
    assertEquals(1, today.getDaysUntil(20));
    assertEquals(3, today.getDaysUntil(22));
  }

  @ParameterizedTest(name = "reward of today granted: {0}")
  @ValueSource(booleans = {false, true})
  @DisplayName("Tracks with missed_days keep count the played days")
  void keepCountsPlayedDays(boolean grantedToday) {
    TrackDefinition monthly = track("monthly", "\"missed_days\":\"keep\",");
    TrackState state =
        grantedToday
            ? playOn(monthly, NOVEMBER_2, NOVEMBER_4, NOVEMBER_6)
            : playOn(monthly, NOVEMBER_2, NOVEMBER_4);

    ClientRewardData.Track today = clientTrack(monthly, state, NOVEMBER_6);

    assertEquals(2, today.getCurrentDayIndex());
    assertEquals(grantedToday ? 3 : 2, today.getNextDayIndex());
    assertEquals(1, today.getDaysUntil(3));
    assertEquals(3, today.getDaysUntil(5));
  }
}
