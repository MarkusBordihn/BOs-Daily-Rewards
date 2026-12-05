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

import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

public class RewardClock {

  public static final String SERVER_TIME_ZONE = "server";

  private final ZoneId zoneId;
  private final int resetHour;

  public RewardClock(ZoneId zoneId, int resetHour) {
    this.zoneId = zoneId == null ? ZoneId.systemDefault() : zoneId;
    this.resetHour = Math.max(0, Math.min(23, resetHour));
  }

  public static RewardClock of(String timeZone, int resetHour) {
    return new RewardClock(parseZone(timeZone), resetHour);
  }

  public static ZoneId parseZone(String timeZone) {
    if (timeZone == null
        || timeZone.isBlank()
        || SERVER_TIME_ZONE.equalsIgnoreCase(timeZone.trim())) {
      return ZoneId.systemDefault();
    }
    try {
      return ZoneId.of(timeZone.trim());
    } catch (DateTimeException exception) {
      return ZoneId.systemDefault();
    }
  }

  public static boolean isValidZone(String timeZone) {
    if (timeZone == null
        || timeZone.isBlank()
        || SERVER_TIME_ZONE.equalsIgnoreCase(timeZone.trim())) {
      return true;
    }
    try {
      ZoneId.of(timeZone.trim());
      return true;
    } catch (DateTimeException exception) {
      return false;
    }
  }

  public LocalDate today(Instant now) {
    LocalDate localDate = LocalDate.ofInstant(now, this.zoneId);
    return now.isBefore(this.dayStart(localDate)) ? localDate.minusDays(1) : localDate;
  }

  public long secondsUntilNextDay(Instant now) {
    Instant nextDayStart = this.dayStart(this.today(now).plusDays(1));
    return Math.max(0, Duration.between(now, nextDayStart).getSeconds());
  }

  // A reset hour inside a daylight saving gap starts the day when the gap ends, one inside an
  // overlap at its first occurrence (ZonedDateTime#of resolution).
  private Instant dayStart(LocalDate date) {
    return date.atTime(this.resetHour, 0).atZone(this.zoneId).toInstant();
  }

  public ZoneId getZoneId() {
    return this.zoneId;
  }
}
