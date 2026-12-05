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
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.markusbordihn.dailyrewards.core.storage.LenientCodecs;
import java.util.List;

public record PendingReward(String period, int day, List<RewardEntry> entries) {

  public PendingReward {
    period = period == null ? "" : period;
    entries = entries == null ? List.of() : List.copyOf(entries);
  }

  public static Codec<PendingReward> codec(Codec<StoredItem> itemCodec) {
    return RecordCodecBuilder.create(
        instance ->
            instance
                .group(
                    Codec.STRING.fieldOf("Period").forGetter(PendingReward::period),
                    Codec.INT.fieldOf("Day").forGetter(PendingReward::day),
                    LenientCodecs.list(RewardEntry.codec(itemCodec))
                        .fieldOf("Rewards")
                        .forGetter(PendingReward::entries))
                .apply(instance, PendingReward::new));
  }

  public PendingReward withPeriod(String period) {
    return new PendingReward(period, this.day, this.entries);
  }

  public PendingReward withEntries(List<RewardEntry> entries) {
    return new PendingReward(this.period, this.day, entries);
  }
}
