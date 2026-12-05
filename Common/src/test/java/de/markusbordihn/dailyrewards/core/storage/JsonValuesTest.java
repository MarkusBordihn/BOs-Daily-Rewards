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

package de.markusbordihn.dailyrewards.core.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class JsonValuesTest {

  private final List<String> problems = new ArrayList<>();

  private static JsonObject json(String text) {
    return JsonParser.parseString(text).getAsJsonObject();
  }

  @Test
  @DisplayName("Missing and null values use the fallback without a problem")
  void missingAndNullUseFallback() {
    JsonObject object = json("{\"value\":null}");

    for (String key : new String[] {"value", "missing"}) {
      assertEquals("fallback", JsonValues.getString(object, key, "fallback"));
      assertNull(JsonValues.getString(object, key, null));
      assertEquals(7, JsonValues.getInt(object, key, 7, this.problems::add));
      assertTrue(JsonValues.getBoolean(object, key, true, this.problems::add));
    }
    assertEquals(List.of(), this.problems);
  }

  @Test
  @DisplayName("Numbers written as strings are read as numbers, also with padding")
  void numbersAsStrings() {
    JsonObject object = json("{\"chance\":\"7\",\"negative\":\"-3\",\"padded\":\" 7 \"}");

    assertEquals(7, JsonValues.getInt(object, "chance", 0, this.problems::add));
    assertEquals(-3, JsonValues.getInt(object, "negative", 0, this.problems::add));
    assertEquals(7, JsonValues.getInt(object, "padded", 0, this.problems::add));
    assertEquals(List.of(), this.problems);
  }

  @Test
  @DisplayName("Bad numbers use the fallback and are reported with key and value")
  void badNumbersAreReported() {
    JsonObject object = json("{\"chance\":\"abc\",\"list\":[1],\"flag\":true}");

    for (String key : new String[] {"chance", "list", "flag"}) {
      assertEquals(7, JsonValues.getInt(object, key, 7, this.problems::add));
    }
    assertEquals(3, this.problems.size(), this.problems::toString);
    assertTrue(this.problems.get(0).contains("chance"), this.problems.get(0));
    assertTrue(this.problems.get(0).contains("abc"), this.problems.get(0));
  }

  @Test
  @DisplayName("Numbers and booleans are read as strings, objects use the fallback")
  void numbersAndBooleansAsStrings() {
    JsonObject object = json("{\"count\":5,\"flag\":true,\"object\":{}}");

    assertEquals("5", JsonValues.getString(object, "count", null));
    assertEquals("true", JsonValues.getString(object, "flag", null));
    assertEquals("fallback", JsonValues.getString(object, "object", "fallback"));
  }

  @Test
  @DisplayName("Booleans written as strings are read in any case")
  void booleansAsStringsInAnyCase() {
    JsonObject object = json("{\"upper\":\"TRUE\",\"mixed\":\"False\"}");

    assertTrue(JsonValues.getBoolean(object, "upper", false, this.problems::add));
    assertFalse(JsonValues.getBoolean(object, "mixed", true, this.problems::add));
  }

  @ParameterizedTest(name = "\"{0}\"")
  @ValueSource(strings = {"yes", " on ", "1", "Yes"})
  @DisplayName("Booleans accept the same true words as daily_rewards.cfg")
  void trueWordsOfConfigAreAccepted(String value) {
    JsonObject object = new JsonObject();
    object.addProperty("flag", value);

    assertTrue(JsonValues.getBoolean(object, "flag", false, this.problems::add));
    assertEquals(List.of(), this.problems);
  }

  @ParameterizedTest(name = "\"{0}\"")
  @ValueSource(strings = {"no", " off ", "0", "No"})
  @DisplayName("Booleans accept the same false words as daily_rewards.cfg")
  void falseWordsOfConfigAreAccepted(String value) {
    JsonObject object = new JsonObject();
    object.addProperty("flag", value);

    assertFalse(JsonValues.getBoolean(object, "flag", true, this.problems::add));
    assertEquals(List.of(), this.problems);
  }

  @Test
  @DisplayName("Unknown boolean values use the fallback and are reported")
  void unknownBooleansAreReported() {
    JsonObject object = json("{\"flag\":\"maybe\"}");

    assertTrue(JsonValues.getBoolean(object, "flag", true, this.problems::add));
    assertEquals(1, this.problems.size(), this.problems::toString);
    assertTrue(this.problems.get(0).contains("maybe"), this.problems.get(0));
  }
}
