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
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.dailyrewards.data.config.JoinReminder;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class JoinReminderScheduleTest {

  private static final LocalDate SUNDAY = LocalDate.of(2026, 12, 27);

  @Test
  void everyLoginIsAlwaysDue() {
    assertTrue(JoinReminderSchedule.isDue(JoinReminder.EVERY_LOGIN, SUNDAY.toString(), SUNDAY));
  }

  @Test
  void oncePerDayWaitsForTheNextRewardDay() {
    assertTrue(JoinReminderSchedule.isDue(JoinReminder.ONCE_PER_DAY, "", SUNDAY));
    assertFalse(JoinReminderSchedule.isDue(JoinReminder.ONCE_PER_DAY, SUNDAY.toString(), SUNDAY));
    assertTrue(
        JoinReminderSchedule.isDue(
            JoinReminder.ONCE_PER_DAY, SUNDAY.toString(), SUNDAY.plusDays(1)));
  }

  @Test
  void oncePerDayFollowsTheResetHour() {
    RewardClock clock = RewardClock.of("UTC", 6);
    LocalDate beforeReset = clock.today(Instant.parse("2026-12-28T05:59:00Z"));
    LocalDate afterReset = clock.today(Instant.parse("2026-12-28T06:00:00Z"));
    assertEquals(SUNDAY, beforeReset);
    assertFalse(
        JoinReminderSchedule.isDue(JoinReminder.ONCE_PER_DAY, SUNDAY.toString(), beforeReset));
    assertTrue(
        JoinReminderSchedule.isDue(JoinReminder.ONCE_PER_DAY, SUNDAY.toString(), afterReset));
  }

  @Test
  void oncePerWeekWaitsForMonday() {
    LocalDate monday = SUNDAY.minusDays(6);
    assertFalse(
        JoinReminderSchedule.isDue(JoinReminder.ONCE_PER_WEEK, monday.toString(), SUNDAY));
    assertTrue(
        JoinReminderSchedule.isDue(
            JoinReminder.ONCE_PER_WEEK, SUNDAY.toString(), SUNDAY.plusDays(1)));
    assertTrue(
        JoinReminderSchedule.isDue(
            JoinReminder.ONCE_PER_WEEK, SUNDAY.toString(), SUNDAY.plusYears(1)));
  }

  @Test
  void brokenDateIsDue() {
    assertTrue(JoinReminderSchedule.isDue(JoinReminder.ONCE_PER_WEEK, "yesterday", SUNDAY));
  }

  @Test
  void parseAcceptsConfigNames() {
    assertEquals(JoinReminder.ONCE_PER_WEEK, JoinReminder.parse(" Once_Per_Week ", null));
    assertEquals("every_login", JoinReminder.EVERY_LOGIN.id());
    assertNull(JoinReminder.parse("sometimes", null));
  }
}
