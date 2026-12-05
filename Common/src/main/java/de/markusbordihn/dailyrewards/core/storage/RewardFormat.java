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

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import de.markusbordihn.dailyrewards.data.rewards.RewardDay;
import de.markusbordihn.dailyrewards.data.rewards.RewardEntry;
import de.markusbordihn.dailyrewards.data.rewards.RewardType;
import de.markusbordihn.dailyrewards.data.rewards.StoredItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;

// Track files use the short JSON reward syntax, world data the item stack layout for data fixers.
public record RewardFormat(Codec<RewardEntry> entry, Codec<RewardDay> day) {

  public static final RewardFormat FILE =
      new RewardFormat(RewardEntry.FILE_CODEC, RewardDay.FILE_CODEC);

  public static RewardFormat stored(Codec<StoredItem> itemCodec) {
    return new RewardFormat(RewardEntry.codec(itemCodec), RewardDay.codec(itemCodec));
  }

  public Codec<List<RewardDay>> days(String path, Consumer<String> problems) {
    return new Codec<>() {
      @Override
      public <T> DataResult<Pair<List<RewardDay>, T>> decode(DynamicOps<T> ops, T input) {
        Optional<Stream<T>> elements = ops.getStream(input).result();
        if (elements.isEmpty()) {
          problems.accept(path + " must be a list.");
          return DataResult.success(Pair.of(List.of(), input));
        }

        List<RewardDay> result = new ArrayList<>();
        for (T element : elements.get().toList()) {
          int dayNumber = result.size() + 1;
          result.add(
              element == null
                  ? RewardDay.EMPTY
                  : RewardFormat.this
                      .day
                      .parse(ops, element)
                      .resultOrPartial(
                          error -> problems.accept(path + " day " + dayNumber + ": " + error))
                      .orElse(RewardDay.EMPTY));
        }
        return DataResult.success(Pair.of(result, input));
      }

      @Override
      public <T> DataResult<T> encode(List<RewardDay> input, DynamicOps<T> ops, T prefix) {
        return RewardFormat.this.day.listOf().encode(input, ops, prefix);
      }
    };
  }

  public Codec<List<RewardEntry>> entries(String path, Consumer<String> problems) {
    return new Codec<>() {
      @Override
      public <T> DataResult<Pair<List<RewardEntry>, T>> decode(DynamicOps<T> ops, T input) {
        List<RewardEntry> result = new ArrayList<>();
        ops.getStream(input)
            .result()
            .orElseGet(Stream::empty)
            .filter(Objects::nonNull)
            .forEach(
                element ->
                    RewardFormat.this
                        .entry
                        .parse(ops, element)
                        .resultOrPartial(error -> problems.accept(path + ": " + error))
                        .filter(entry -> entry.type() != RewardType.EMPTY)
                        .ifPresent(result::add));
        return DataResult.success(Pair.of(result, input));
      }

      @Override
      public <T> DataResult<T> encode(List<RewardEntry> input, DynamicOps<T> ops, T prefix) {
        return RewardFormat.this.entry.listOf().encode(input, ops, prefix);
      }
    };
  }
}
