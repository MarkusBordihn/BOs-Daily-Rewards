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

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.RecordBuilder;
import de.markusbordihn.dailyrewards.core.storage.LenientCodecs;
import de.markusbordihn.dailyrewards.core.storage.RewardFormat;
import de.markusbordihn.dailyrewards.data.rewards.RewardEntry;
import de.markusbordihn.dailyrewards.data.rewards.RewardRarity;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.function.Consumer;
import java.util.stream.Stream;

public record RarityPools(Map<RewardRarity, RarityPool> pools) {

  public static final RarityPools EMPTY = new RarityPools(Map.of());
  private static final String POOLS_KEY = "pools";
  private static final String WEIGHTS_KEY = "weights";
  private static final String UNLOCK_DAYS_KEY = "unlock_days";

  public RarityPools {
    Map<RewardRarity, RarityPool> sortedPools = new EnumMap<>(RewardRarity.class);
    if (pools != null) {
      sortedPools.putAll(pools);
    }
    pools = Collections.unmodifiableMap(sortedPools);
  }

  public static MapCodec<RarityPools> mapCodec(RewardFormat format, Consumer<String> problems) {
    return new MapCodec<>() {
      @Override
      public <T> Stream<T> keys(DynamicOps<T> ops) {
        return Stream.of(POOLS_KEY, WEIGHTS_KEY, UNLOCK_DAYS_KEY).map(ops::createString);
      }

      @Override
      public <T> DataResult<RarityPools> decode(DynamicOps<T> ops, MapLike<T> input) {
        Map<String, T> pools = objectEntries(ops, input, POOLS_KEY, problems);
        Map<String, T> weights = objectEntries(ops, input, WEIGHTS_KEY, problems);
        Map<String, T> unlockDays = objectEntries(ops, input, UNLOCK_DAYS_KEY, problems);
        reportUnknownRarities(weights, WEIGHTS_KEY, problems);
        reportUnknownRarities(unlockDays, UNLOCK_DAYS_KEY, problems);
        reportUnknownRarities(pools, POOLS_KEY, problems);

        Map<RewardRarity, RarityPool> result = new EnumMap<>(RewardRarity.class);
        pools.forEach(
            (key, entries) ->
                RewardRarity.byId(key)
                    .ifPresent(
                        rarity -> {
                          String rarityId = rarity.id();
                          int weight =
                              number(
                                  ops,
                                  weights.get(rarityId),
                                  rarity.defaultWeight(),
                                  "fill.weights." + rarityId,
                                  problems);
                          if (weight < 0) {
                            problems.accept(
                                "fill.weights." + rarityId + " must not be negative, using 0.");
                          }
                          int unlockAfterDays =
                              number(
                                  ops,
                                  unlockDays.get(rarityId),
                                  rarity.defaultUnlockDays(),
                                  "fill.unlock_days." + rarityId,
                                  problems);
                          if (unlockAfterDays < 0) {
                            problems.accept(
                                "fill.unlock_days." + rarityId + " must not be negative, using 0.");
                          }
                          List<RewardEntry> poolEntries =
                              format
                                  .entries("fill.pools." + rarityId, problems)
                                  .parse(ops, entries)
                                  .result()
                                  .orElse(List.of());
                          result.put(rarity, new RarityPool(poolEntries, weight, unlockAfterDays));
                        }));
        return DataResult.success(new RarityPools(result));
      }

      @Override
      public <T> RecordBuilder<T> encode(
          RarityPools input, DynamicOps<T> ops, RecordBuilder<T> prefix) {
        if (input.pools().isEmpty()) {
          return prefix;
        }

        RecordBuilder<T> pools = ops.mapBuilder();
        RecordBuilder<T> weights = ops.mapBuilder();
        RecordBuilder<T> unlockDays = ops.mapBuilder();
        Codec<List<RewardEntry>> entries = format.entry().listOf();
        input
            .pools()
            .forEach(
                (rarity, pool) -> {
                  pools.add(rarity.id(), entries.encodeStart(ops, pool.entries()));
                  weights.add(rarity.id(), ops.createInt(pool.weight()));
                  unlockDays.add(rarity.id(), ops.createInt(pool.unlockDays()));
                });
        return prefix
            .add(POOLS_KEY, pools.build(ops.empty()))
            .add(WEIGHTS_KEY, weights.build(ops.empty()))
            .add(UNLOCK_DAYS_KEY, unlockDays.build(ops.empty()));
      }
    };
  }

  private static <T> Map<String, T> objectEntries(
      DynamicOps<T> ops, MapLike<T> input, String key, Consumer<String> problems) {
    Map<String, T> result = new LinkedHashMap<>();
    T value = input.get(key);
    if (value == null) {
      return result;
    }

    Optional<MapLike<T>> map = ops.getMap(value).result();
    if (map.isEmpty()) {
      problems.accept(key + " must be an object.");
      return result;
    }
    map.get()
        .entries()
        .forEach(
            entry ->
                ops.getStringValue(entry.getFirst())
                    .result()
                    .ifPresent(name -> result.put(name, entry.getSecond())));
    return result;
  }

  private static <T> int number(
      DynamicOps<T> ops, T value, int fallback, String key, Consumer<String> problems) {
    if (value == null) {
      return fallback;
    }

    DataResult<Integer> number = LenientCodecs.NUMBER.parse(ops, value);
    number
        .error()
        .ifPresent(
            error ->
                problems.accept(
                    "Invalid value for "
                        + key
                        + ": "
                        + error.message()
                        + " Using "
                        + fallback
                        + "."));
    return number.result().orElse(fallback);
  }

  private static void reportUnknownRarities(
      Map<String, ?> values, String key, Consumer<String> problems) {
    for (String rarityKey : values.keySet()) {
      if (RewardRarity.byId(rarityKey).isEmpty()) {
        problems.accept("Unknown rarity \"" + rarityKey + "\" in fill." + key + ".");
      }
    }
  }

  public boolean isEmpty() {
    return this.pools.values().stream().allMatch(pool -> pool.entries().isEmpty());
  }

  public List<RewardRarity> unlocked(int unlockedDays) {
    return this.pools.entrySet().stream()
        .filter(pool -> pool.getValue().isAvailable(unlockedDays))
        .map(Map.Entry::getKey)
        .toList();
  }

  public Optional<RewardEntry> roll(Random random, int unlockedDays) {
    List<RewardRarity> unlockedRarities = this.unlocked(unlockedDays);
    int totalWeight =
        unlockedRarities.stream().mapToInt(rarity -> this.pools.get(rarity).weight()).sum();
    if (totalWeight <= 0) {
      return Optional.empty();
    }

    int remainingWeight = random.nextInt(totalWeight);
    for (RewardRarity rarity : unlockedRarities) {
      RarityPool pool = this.pools.get(rarity);
      remainingWeight -= pool.weight();
      if (remainingWeight < 0) {
        RewardEntry entry = pool.entries().get(random.nextInt(pool.entries().size()));
        return Optional.of(entry.withRarity(rarity));
      }
    }
    return Optional.empty();
  }

  public RarityPools withPool(RewardRarity rarity, RarityPool pool) {
    Map<RewardRarity, RarityPool> updatedPools = new EnumMap<>(RewardRarity.class);
    updatedPools.putAll(this.pools);
    updatedPools.put(rarity, pool);
    return new RarityPools(updatedPools);
  }
}

