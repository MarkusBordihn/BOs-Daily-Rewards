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

package de.markusbordihn.dailyrewards.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import de.markusbordihn.dailyrewards.data.track.MissedDayPolicy;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class LenientEnumsTest {

  @ParameterizedTest(name = "\"{0}\"")
  @ValueSource(strings = {"reset", "RESET", "Reset", "  reset ", "\treset\n"})
  @DisplayName("Values are read in any case and with padding")
  void readsAnyCaseAndPadding(String value) {
    assertEquals(
        MissedDayPolicy.RESET,
        LenientEnums.parse(MissedDayPolicy.class, value, MissedDayPolicy.KEEP));
  }

  @ParameterizedTest(name = "\"{0}\"")
  @ValueSource(strings = {"", "   ", "resets", "re set", "calendar!", "1"})
  @DisplayName("Blank and unknown values use the fallback")
  void blankAndUnknownUseFallback(String value) {
    assertEquals(
        MissedDayPolicy.KEEP,
        LenientEnums.parse(MissedDayPolicy.class, value, MissedDayPolicy.KEEP));
  }

  @Test
  @DisplayName("Null uses the fallback, which may itself be null")
  void nullUsesFallback() {
    assertEquals(
        MissedDayPolicy.KEEP,
        LenientEnums.parse(MissedDayPolicy.class, null, MissedDayPolicy.KEEP));
    assertNull(LenientEnums.parse(MissedDayPolicy.class, "unknown", null));
    assertNull(LenientEnums.parseUntrimmed(MissedDayPolicy.class, null, null));
  }

  @Test
  @DisplayName("parseUntrimmed ignores case but not padding")
  void parseUntrimmedKeepsPadding() {
    assertEquals(
        MissedDayPolicy.CALENDAR,
        LenientEnums.parseUntrimmed(MissedDayPolicy.class, "Calendar", MissedDayPolicy.KEEP));
    assertEquals(
        MissedDayPolicy.KEEP,
        LenientEnums.parseUntrimmed(MissedDayPolicy.class, " calendar", MissedDayPolicy.KEEP));
  }
}
