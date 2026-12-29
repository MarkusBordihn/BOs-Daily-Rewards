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

package de.markusbordihn.dailyrewards.client.screen;

import de.markusbordihn.dailyrewards.data.config.DateFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Locale;

final class DateTexts {

  private static final DateTimeFormatter ISO_WITHOUT_YEAR = DateTimeFormatter.ofPattern("MM-dd");

  private DateTexts() {}

  static String date(DateFormat dateFormat, LocalDate date, Locale locale) {
    return dateFormat == DateFormat.ISO
        ? date.toString()
        : dayAndMonth(dateFormat, date, TextStyle.FULL, locale);
  }

  static String period(DateFormat dateFormat, LocalDate start, LocalDate end, Locale locale) {
    if (dateFormat == DateFormat.ISO) {
      // A second year does not fit next to the progress on the banner screen.
      return start + " - " + ISO_WITHOUT_YEAR.format(end);
    }

    return dayAndMonth(dateFormat, start, TextStyle.SHORT, locale)
        + " - "
        + dayAndMonth(dateFormat, end, TextStyle.SHORT, locale);
  }

  private static String dayAndMonth(
      DateFormat dateFormat, LocalDate date, TextStyle monthStyle, Locale locale) {
    String month = date.getMonth().getDisplayName(monthStyle, locale);
    return dateFormat == DateFormat.MONTH_FIRST
        ? month + " " + date.getDayOfMonth()
        : date.getDayOfMonth() + ". " + month;
  }
}
