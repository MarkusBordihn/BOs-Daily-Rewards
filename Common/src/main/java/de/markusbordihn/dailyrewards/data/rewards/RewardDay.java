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

import com.mojang.serialization.Codec;
import de.markusbordihn.dailyrewards.core.storage.LenientCodecs;
import de.markusbordihn.dailyrewards.core.storage.RewardSyntax;
import java.util.List;
import java.util.Objects;

public record RewardDay(List<RewardEntry> entries) {

  public static final RewardDay EMPTY = new RewardDay(List.of());
  public static final Codec<RewardDay> FILE_CODEC =
      LenientCodecs.json(RewardSyntax::parseDay, RewardSyntax::dayToJson);

  public RewardDay {
    entries =
        entries == null
            ? List.of()
            : entries.stream()
                .filter(Objects::nonNull)
                .filter(entry -> entry.type() != RewardType.EMPTY)
                .toList();
  }

  public static RewardDay of(RewardEntry... entries) {
    return new RewardDay(List.of(entries));
  }

  public static Codec<RewardDay> codec(Codec<StoredItem> itemCodec) {
    return LenientCodecs.list(RewardEntry.codec(itemCodec))
        .xmap(RewardDay::new, RewardDay::entries);
  }

  public List<RewardEntry> claimableEntries() {
    return this.entries.stream().filter(RewardEntry::isClaimable).toList();
  }

  public boolean hasClaimableEntries() {
    return this.entries.stream().anyMatch(RewardEntry::isClaimable);
  }

  public boolean isEmpty() {
    return this.entries.isEmpty();
  }

  public boolean isSkipDay() {
    return !this.entries.isEmpty()
        && this.entries.stream().allMatch(entry -> entry.type() == RewardType.SKIP_DAY);
  }

  public boolean isLockDay() {
    return !this.entries.isEmpty()
        && this.entries.stream().allMatch(entry -> entry.type() == RewardType.LOCK_DAY);
  }

  public RewardEntry displayEntry() {
    if (this.entries.isEmpty()) {
      return RewardEntry.EMPTY;
    }

    for (RewardEntry entry : this.entries) {
      if (entry.type() == RewardType.ITEM) {
        return entry;
      }
    }
    return this.entries.get(0);
  }

  @Override
  public String toString() {
    return this.entries.toString();
  }
}
