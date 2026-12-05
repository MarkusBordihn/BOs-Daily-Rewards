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
import java.util.Optional;

public enum RewardRarity {
  COMMON(40, 0),
  UNCOMMON(30, 0),
  RARE(15, 30),
  EPIC(10, 90),
  LEGENDARY(5, 180);

  private final String serializedName = this.name().toLowerCase(Locale.ROOT);
  private final int defaultWeight;
  private final int defaultUnlockDays;

  RewardRarity(int defaultWeight, int defaultUnlockDays) {
    this.defaultWeight = defaultWeight;
    this.defaultUnlockDays = defaultUnlockDays;
  }

  public static Optional<RewardRarity> byId(String value) {
    return Optional.ofNullable(LenientEnums.parse(RewardRarity.class, value, null));
  }

  public static RewardRarity parse(String value) {
    return LenientEnums.parse(RewardRarity.class, value, COMMON);
  }

  public int defaultWeight() {
    return this.defaultWeight;
  }

  public int defaultUnlockDays() {
    return this.defaultUnlockDays;
  }

  public String id() {
    return this.serializedName;
  }
}
