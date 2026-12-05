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

package de.markusbordihn.dailyrewards.core;

import de.markusbordihn.dailyrewards.data.rewards.RewardEntry;
import de.markusbordihn.dailyrewards.data.rewards.RewardRarity;
import java.util.List;

public record RarityPool(List<RewardEntry> entries, int weight, int unlockDays) {

  public static final RarityPool EMPTY = new RarityPool(List.of(), 0, 0);

  public RarityPool {
    entries = entries == null ? List.of() : List.copyOf(entries);
    weight = Math.max(0, weight);
    unlockDays = Math.max(0, unlockDays);
  }

  public static RarityPool withDefaults(RewardRarity rarity, List<RewardEntry> entries) {
    return new RarityPool(entries, rarity.defaultWeight(), rarity.defaultUnlockDays());
  }

  public boolean isAvailable(int unlockedDays) {
    return !this.entries.isEmpty() && this.weight > 0 && this.unlockDays <= unlockedDays;
  }

  public RarityPool withEntries(List<RewardEntry> entries) {
    return new RarityPool(entries, this.weight, this.unlockDays);
  }

  public RarityPool withWeight(int weight) {
    return new RarityPool(this.entries, weight, this.unlockDays);
  }

  public RarityPool withUnlockDays(int unlockDays) {
    return new RarityPool(this.entries, this.weight, unlockDays);
  }
}

