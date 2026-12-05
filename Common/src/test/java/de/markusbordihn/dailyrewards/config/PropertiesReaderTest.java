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

package de.markusbordihn.dailyrewards.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PropertiesReaderTest {

  private static final String KEY = "option";

  private final List<String> problems = new ArrayList<>();

  private PropertiesReader reader(String value) {
    Properties properties = new Properties();
    if (value != null) {
      properties.setProperty(KEY, value);
    }
    return new PropertiesReader(properties, this.problems::add);
  }

  @Test
  @DisplayName("Missing keys use the fallback without a problem")
  void missingKeysUseFallback() {
    PropertiesReader reader = this.reader(null);

    assertEquals("fallback", reader.getString(KEY, "fallback"));
    assertEquals(7, reader.getInt(KEY, 7));
    assertTrue(reader.getBoolean(KEY, true));
    assertEquals(List.of(), this.problems);
  }

  @Test
  @DisplayName("Strings are trimmed and a blank string stays blank")
  void stringsAreTrimmed() {
    assertEquals("Europe/Berlin", this.reader("  Europe/Berlin \t").getString(KEY, "server"));
    assertEquals("", this.reader("   ").getString(KEY, "server"));
  }

  @Test
  @DisplayName("Numbers are read with padding and negative sign")
  void numbersAreReadWithPadding() {
    assertEquals(42, this.reader(" 42 ").getInt(KEY, 0));
    assertEquals(-5, this.reader("-5").getInt(KEY, 0));
    assertEquals(List.of(), this.problems);
  }

  @ParameterizedTest(name = "\"{0}\"")
  @ValueSource(strings = {"six", "4.5", "1e3", "99999999999", "0x10", ""})
  @DisplayName("Bad numbers use the fallback")
  void badNumbersUseFallback(String value) {
    assertEquals(30, this.reader(value).getInt(KEY, 30));
  }

  @Test
  @DisplayName("A bad number is reported with key, value and fallback")
  void badNumberIsReported() {
    this.reader("six").getInt(KEY, 30);

    assertEquals(1, this.problems.size());
    assertTrue(this.problems.get(0).contains(KEY), this.problems.get(0));
    assertTrue(this.problems.get(0).contains("six"), this.problems.get(0));
    assertTrue(this.problems.get(0).contains("30"), this.problems.get(0));
  }

  @ParameterizedTest(name = "\"{0}\"")
  @ValueSource(strings = {"true", "TRUE", " True ", "yes", "YES", "on", "On", "1"})
  @DisplayName("Booleans accept true, yes, on and 1 in any case")
  void trueValuesAreAccepted(String value) {
    assertTrue(this.reader(value).getBoolean(KEY, false));
    assertEquals(List.of(), this.problems);
  }

  @ParameterizedTest(name = "\"{0}\"")
  @ValueSource(strings = {"false", "FALSE", " False ", "no", "NO", "off", "Off", "0"})
  @DisplayName("Booleans accept false, no, off and 0 in any case")
  void falseValuesAreAccepted(String value) {
    assertFalse(this.reader(value).getBoolean(KEY, true));
    assertEquals(List.of(), this.problems);
  }

  @ParameterizedTest(name = "\"{0}\"")
  @ValueSource(strings = {"maybe", "2", "y", "enabled"})
  @DisplayName("Unknown boolean values use the fallback and are reported")
  void unknownBooleansAreReported(String value) {
    assertTrue(this.reader(value).getBoolean(KEY, true));
    assertEquals(1, this.problems.size(), this.problems::toString);
  }

  @Test
  @DisplayName("A blank boolean uses the fallback and is reported like a blank number")
  void blankBooleanUsesFallbackAndIsReported() {
    assertTrue(this.reader("  ").getBoolean(KEY, true));
    assertFalse(this.reader("").getBoolean(KEY, false));
    this.reader("").getInt(KEY, 0);
    assertEquals(3, this.problems.size(), this.problems::toString);
  }

  @ParameterizedTest(name = "\"{0}\"")
  @ValueSource(strings = {"-1", "24", "99"})
  @DisplayName("Numbers outside the range use the fallback and are reported")
  void outOfRangeNumbersAreReported(String value) {
    assertEquals(6, this.reader(value).getInt(KEY, 6, 0, 23));
    assertEquals(1, this.problems.size(), this.problems::toString);
    assertTrue(this.problems.get(0).contains("0 to 23"), this.problems.get(0));
  }

  @Test
  @DisplayName("An unknown choice uses the fallback and is reported with the allowed values")
  void unknownChoiceIsReported() {
    assertEquals(
        "drop", this.reader(" drop ").getChoice(KEY, "keep", "drop"::equals, "keep or drop"));
    assertEquals(List.of(), this.problems);

    assertEquals(
        "keep", this.reader("trash").getChoice(KEY, "keep", "drop"::equals, "keep or drop"));
    assertEquals(1, this.problems.size(), this.problems::toString);
    assertTrue(this.problems.get(0).contains("keep or drop"), this.problems.get(0));
  }
}
