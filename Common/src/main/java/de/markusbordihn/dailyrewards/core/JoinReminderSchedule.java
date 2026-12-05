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

import de.markusbordihn.dailyrewards.data.config.JoinReminder;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.IsoFields;

public class JoinReminderSchedule {

  private JoinReminderSchedule() {}

  public static boolean isDue(JoinReminder reminder, String lastRemindedDate, LocalDate today) {
    if (reminder == JoinReminder.EVERY_LOGIN
        || lastRemindedDate == null
        || lastRemindedDate.isBlank()) {
      return true;
    }

    LocalDate lastReminded;
    try {
      lastReminded = LocalDate.parse(lastRemindedDate);
    } catch (DateTimeParseException exception) {
      return true;
    }
    return switch (reminder) {
      case EVERY_LOGIN -> true;
      case ONCE_PER_DAY -> !lastReminded.equals(today);
      case ONCE_PER_WEEK -> !isSameIsoWeek(lastReminded, today);
    };
  }

  private static boolean isSameIsoWeek(LocalDate first, LocalDate second) {
    return first.get(IsoFields.WEEK_BASED_YEAR) == second.get(IsoFields.WEEK_BASED_YEAR)
        && first.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
            == second.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR);
  }
}
