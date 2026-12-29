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

import static org.junit.jupiter.api.Assertions.assertEquals;

import de.markusbordihn.dailyrewards.data.config.DateFormat;
import java.time.LocalDate;
import java.util.Locale;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DateTextsTest {

  @ParameterizedTest(name = "{0}")
  @CsvSource({
    "DAY_FIRST, 7. November, 28. Nov - 4. Dec",
    "MONTH_FIRST, November 7, Nov 28 - Dec 4",
    "ISO, 2026-11-07, 2026-11-28 - 12-04"
  })
  @DisplayName("Dates and event periods follow the configured date format")
  void datesFollowTheFormat(DateFormat dateFormat, String expectedDate, String expectedPeriod) {
    assertEquals(
        expectedDate, DateTexts.date(dateFormat, LocalDate.of(2026, 11, 7), Locale.ENGLISH));
    assertEquals(
        expectedPeriod,
        DateTexts.period(
            dateFormat, LocalDate.of(2026, 11, 28), LocalDate.of(2026, 12, 4), Locale.ENGLISH));
  }
}
