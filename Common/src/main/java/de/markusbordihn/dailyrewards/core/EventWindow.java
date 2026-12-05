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

import java.time.LocalDate;
import java.time.MonthDay;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;

public record EventWindow(
    LocalDate fixedStart, LocalDate fixedEnd, MonthDay recurringStart, MonthDay recurringEnd) {

  private static final int LEAP_YEAR = 2000;

  public static EventWindow parse(String start, String end) {
    if (start == null || end == null || start.isBlank() || end.isBlank()) {
      throw new IllegalArgumentException("Event tracks need a \"start\" and an \"end\" date.");
    }
    String startText = start.trim();
    String endText = end.trim();
    try {
      if (startText.length() == 5 && endText.length() == 5) {
        return new EventWindow(
            null, null, MonthDay.parse("--" + startText), MonthDay.parse("--" + endText));
      }
      LocalDate startDate = LocalDate.parse(startText);
      LocalDate endDate = LocalDate.parse(endText);
      if (endDate.isBefore(startDate)) {
        throw new IllegalArgumentException("Event end " + end + " is before start " + start);
      }
      return new EventWindow(startDate, endDate, null, null);
    } catch (DateTimeParseException exception) {
      throw new IllegalArgumentException(
          "Invalid event date, use MM-dd (yearly) or yyyy-MM-dd: " + start + " / " + end);
    }
  }

  public LocalDate getStartDate(LocalDate date) {
    LocalDate[] range = this.getRange(date);
    return range == null ? null : range[0];
  }

  public LocalDate getEndDate(LocalDate date) {
    LocalDate[] range = this.getRange(date);
    return range == null ? null : range[1];
  }

  public boolean contains(LocalDate date) {
    return this.getRange(date) != null;
  }

  public int maxLength() {
    if (this.fixedStart != null) {
      return (int) ChronoUnit.DAYS.between(this.fixedStart, this.fixedEnd) + 1;
    }
    boolean crossesYear = this.recurringEnd.isBefore(this.recurringStart);
    LocalDate start = this.recurringStart.atYear(LEAP_YEAR);
    LocalDate end = this.recurringEnd.atYear(LEAP_YEAR + (crossesYear ? 1 : 0));
    return (int) ChronoUnit.DAYS.between(start, end) + 1;
  }

  private LocalDate[] getRange(LocalDate date) {
    if (this.fixedStart != null) {
      if (date.isBefore(this.fixedStart) || date.isAfter(this.fixedEnd)) {
        return null;
      }
      return new LocalDate[] {this.fixedStart, this.fixedEnd};
    }
    boolean crossesYear = this.recurringEnd.isBefore(this.recurringStart);
    for (int yearOffset = -1; yearOffset <= 0; yearOffset++) {
      LocalDate start = this.recurringStart.atYear(date.getYear() + yearOffset);
      LocalDate end = this.recurringEnd.atYear(start.getYear() + (crossesYear ? 1 : 0));
      if (!date.isBefore(start) && !date.isAfter(end)) {
        return new LocalDate[] {start, end};
      }
    }
    return null;
  }

  public String startText() {
    return this.fixedStart != null ? this.fixedStart.toString() : format(this.recurringStart);
  }

  public String endText() {
    return this.fixedEnd != null ? this.fixedEnd.toString() : format(this.recurringEnd);
  }

  private static String format(MonthDay monthDay) {
    return String.format("%02d-%02d", monthDay.getMonthValue(), monthDay.getDayOfMonth());
  }
}
