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

import de.markusbordihn.dailyrewards.core.storage.LenientText;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Properties;
import java.util.function.Consumer;
import java.util.function.Predicate;

public class PropertiesReader {

  private final Properties properties;
  private final Consumer<String> problemReporter;

  public PropertiesReader(Properties properties, Consumer<String> problemReporter) {
    this.properties = properties;
    this.problemReporter = problemReporter;
  }

  public String getString(String key, String fallback) {
    String value = this.properties.getProperty(key);
    return value == null ? fallback : value.trim();
  }

  public int getInt(String key, int fallback) {
    String value = this.properties.getProperty(key);
    if (value == null) {
      return fallback;
    }

    OptionalInt number = LenientText.parseInt(value);
    if (number.isEmpty()) {
      this.problemReporter.accept(
          "Invalid number for " + key + ": \"" + value + "\", using " + fallback + ".");
      return fallback;
    }
    return number.getAsInt();
  }

  public int getInt(String key, int fallback, int minimum, int maximum) {
    int value = this.getInt(key, fallback);
    if (value >= minimum && value <= maximum) {
      return value;
    }

    String range =
        maximum == Integer.MAX_VALUE ? "at least " + minimum : minimum + " to " + maximum;
    this.problemReporter.accept(
        "Invalid number for "
            + key
            + ": \""
            + value
            + "\", use "
            + range
            + ". Using "
            + fallback
            + ".");
    return fallback;
  }

  public boolean getBoolean(String key, boolean fallback) {
    String value = this.properties.getProperty(key);
    if (value == null) {
      return fallback;
    }

    Optional<Boolean> flag = LenientText.parseBoolean(value);
    if (flag.isEmpty()) {
      this.problemReporter.accept(
          "Invalid value for "
              + key
              + ": \""
              + value
              + "\", use true or false. Using "
              + fallback
              + ".");
      return fallback;
    }
    return flag.get();
  }

  public String getChoice(
      String key, String fallback, Predicate<String> isValid, String allowedValues) {
    String value = this.getString(key, fallback);
    if (isValid.test(value)) {
      return value;
    }

    this.problemReporter.accept(
        "Invalid value for "
            + key
            + ": \""
            + value
            + "\", use "
            + allowedValues
            + ". Using "
            + (fallback.isEmpty() ? "empty" : fallback)
            + ".");
    return fallback;
  }
}
