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

package de.markusbordihn.dailyrewards.data.rewards;

import de.markusbordihn.dailyrewards.data.LenientEnums;
import java.util.Locale;

public enum RewardType {
  ITEM,
  COMMAND,
  LOOT_TABLE,
  XP,
  SKIP_DAY,
  EMPTY;

  // lock_day was removed in 6.1.0, tracks and 5.x configs that still use it get a skip day.
  public static final String REMOVED_LOCK_DAY_ID = "lock_day";

  private final String serializedName = this.name().toLowerCase(Locale.ROOT);

  public static RewardType parse(String value) {
    if (value != null && REMOVED_LOCK_DAY_ID.equals(value.trim().toLowerCase(Locale.ROOT))) {
      return SKIP_DAY;
    }

    return LenientEnums.parse(RewardType.class, value, EMPTY);
  }

  public String id() {
    return this.serializedName;
  }
}
