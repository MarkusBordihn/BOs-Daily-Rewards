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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RewardClockTest {

  private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

  @Test
  @DisplayName("Reward day starts at the reset hour of the configured time zone")
  void rewardDayStartsAtResetHour() {
    RewardClock clock = new RewardClock(BERLIN, 6);

    assertEquals(
        LocalDate.of(2026, 3, 9), clock.today(Instant.parse("2026-03-10T04:59:59Z")));
    assertEquals(
        LocalDate.of(2026, 3, 10), clock.today(Instant.parse("2026-03-10T05:00:00Z")));
  }

  @Test
  @DisplayName("Seconds until the next day count down to the reset hour")
  void secondsUntilNextDayCountToResetHour() {
    RewardClock clock = new RewardClock(BERLIN, 6);

    assertEquals(3600, clock.secondsUntilNextDay(Instant.parse("2026-03-10T04:00:00Z")));
    assertEquals(86400, clock.secondsUntilNextDay(Instant.parse("2026-03-10T05:00:00Z")));
  }

  @Test
  @DisplayName("Reward day starts at 6:00 in New York in winter and summer")
  void rewardDayStartsAtSixInNewYork() {
    RewardClock clock = RewardClock.of("America/New_York", 6);

    assertEquals(
        LocalDate.of(2026, 1, 14), clock.today(Instant.parse("2026-01-15T10:59:59Z")));
    assertEquals(
        LocalDate.of(2026, 1, 15), clock.today(Instant.parse("2026-01-15T11:00:00Z")));
    assertEquals(
        LocalDate.of(2026, 7, 14), clock.today(Instant.parse("2026-07-15T09:59:59Z")));
    assertEquals(
        LocalDate.of(2026, 7, 15), clock.today(Instant.parse("2026-07-15T10:00:00Z")));
  }

  @Test
  @DisplayName("Reward day starts at the reset hour on the day daylight saving time starts")
  void rewardDayStartsAtResetHourOnDaylightSavingDay() {
    RewardClock clock = RewardClock.of("America/New_York", 6);

    assertEquals(
        LocalDate.of(2026, 3, 7), clock.today(Instant.parse("2026-03-08T09:59:59Z")));
    assertEquals(
        LocalDate.of(2026, 3, 8),
        clock.today(Instant.parse("2026-03-08T10:00:00Z")),
        "06:00 EDT on 2026-03-08 belongs to the new reward day");
    assertEquals(
        LocalDate.of(2026, 10, 31), clock.today(Instant.parse("2026-11-01T10:59:59Z")));
    assertEquals(
        LocalDate.of(2026, 11, 1),
        clock.today(Instant.parse("2026-11-01T11:00:00Z")),
        "06:00 EST on 2026-11-01 belongs to the new reward day");
  }

  @Test
  @DisplayName("Seconds until the next day reach the reset hour on daylight saving days")
  void secondsUntilNextDayOnDaylightSavingDays() {
    RewardClock clock = RewardClock.of("America/New_York", 6);

    assertEquals(18000, clock.secondsUntilNextDay(Instant.parse("2026-03-08T05:00:00Z")));
    assertEquals(82800, clock.secondsUntilNextDay(Instant.parse("2026-03-07T11:00:00Z")));
    assertEquals(90000, clock.secondsUntilNextDay(Instant.parse("2026-10-31T10:00:00Z")));
    assertEquals(86400, clock.secondsUntilNextDay(Instant.parse("2026-11-01T11:00:00Z")));
  }

  @Test
  @DisplayName("Reset hour in the skipped or repeated hour starts the day at the first match")
  void resetHourInDaylightSavingGapAndOverlap() {
    RewardClock gapClock = RewardClock.of("America/New_York", 2);
    assertEquals(
        LocalDate.of(2026, 3, 7), gapClock.today(Instant.parse("2026-03-08T06:59:59Z")));
    assertEquals(
        LocalDate.of(2026, 3, 8),
        gapClock.today(Instant.parse("2026-03-08T07:00:00Z")),
        "02:00 does not exist on 2026-03-08, the day starts at 03:00 EDT");

    RewardClock overlapClock = RewardClock.of("America/New_York", 1);
    assertEquals(
        LocalDate.of(2026, 10, 31), overlapClock.today(Instant.parse("2026-11-01T04:59:59Z")));
    assertEquals(
        LocalDate.of(2026, 11, 1),
        overlapClock.today(Instant.parse("2026-11-01T05:00:00Z")),
        "the first 01:00 (EDT) on 2026-11-01 starts the day");
    assertEquals(90000, overlapClock.secondsUntilNextDay(Instant.parse("2026-11-01T05:00:00Z")));
  }

  @Test
  @DisplayName("Invalid time zones fall back to the server zone")
  void invalidTimeZoneFallsBackToServerZone() {
    assertFalse(RewardClock.isValidZone("Mars/Olympus"));
    assertTrue(RewardClock.isValidZone(RewardClock.SERVER_TIME_ZONE));
    assertEquals(ZoneId.systemDefault(), RewardClock.of("Mars/Olympus", 0).getZoneId());
  }
}
