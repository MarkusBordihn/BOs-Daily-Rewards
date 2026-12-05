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

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Consumer;

public class JsonValues {

  private JsonValues() {}

  public static String getString(JsonObject object, String key, String fallback) {
    JsonElement element = object.get(key);
    return element != null && element.isJsonPrimitive() ? element.getAsString() : fallback;
  }

  public static int getInt(
      JsonObject object, String key, int fallback, Consumer<String> problemReporter) {
    JsonElement element = object.get(key);
    if (element == null || element.isJsonNull()) {
      return fallback;
    }

    OptionalInt number =
        element.isJsonPrimitive()
            ? LenientText.parseInt(element.getAsString())
            : OptionalInt.empty();
    if (number.isEmpty()) {
      problemReporter.accept("Invalid number for " + key + ": " + element);
      return fallback;
    }
    return number.getAsInt();
  }

  public static boolean getBoolean(
      JsonObject object, String key, boolean fallback, Consumer<String> problemReporter) {
    JsonElement element = object.get(key);
    if (element == null || element.isJsonNull()) {
      return fallback;
    }

    Optional<Boolean> flag =
        element.isJsonPrimitive()
            ? LenientText.parseBoolean(element.getAsString())
            : Optional.empty();
    if (flag.isEmpty()) {
      problemReporter.accept("Invalid value for " + key + ": " + element + ", use true or false");
      return fallback;
    }
    return flag.get();
  }
}
