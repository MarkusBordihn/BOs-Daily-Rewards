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

package de.markusbordihn.dailyrewards.data.config;

import java.util.Locale;

public enum ClassicView {
  COMPACT,
  OVERVIEW,
  SPECIAL_OVERVIEW;

  private final String serializedName = this.name().toLowerCase(Locale.ROOT);

  // Daily Rewards 5.x names: COMPACT, DEFAULT_OVERVIEW, SPECIAL_OVERVIEW.
  public static ClassicView parse(String value, ClassicView fallback) {
    if (value == null || value.isBlank()) {
      return fallback;
    }
    return switch (value.trim().toUpperCase(Locale.ROOT).replace('-', '_')) {
      case "COMPACT" -> COMPACT;
      case "OVERVIEW", "DEFAULT_OVERVIEW" -> OVERVIEW;
      case "SPECIAL_OVERVIEW", "SPECIAL" -> SPECIAL_OVERVIEW;
      default -> fallback;
    };
  }

  public String id() {
    return this.serializedName;
  }
}
