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
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.markusbordihn.dailyrewards.core.storage.LenientCodecs;
import de.markusbordihn.dailyrewards.core.storage.RewardFormat;
import de.markusbordihn.dailyrewards.data.LenientEnums;
import de.markusbordihn.dailyrewards.data.rewards.RewardEntry;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;

public record FillSettings(
    Mode mode,
    List<RewardEntry> normal,
    List<RewardEntry> rare,
    int rareChance,
    List<RewardEntry> lootBag,
    int lootBagChance,
    RarityPools pools) {

  public static final int DEFAULT_RARE_CHANCE = 7;
  public static final int DEFAULT_LOOT_BAG_CHANCE = 15;
  public static final FillSettings NONE =
      new FillSettings(Mode.NONE, List.of(), List.of(), 0, List.of(), 0, RarityPools.EMPTY);

  public FillSettings {
    mode = mode == null ? Mode.NONE : mode;
    normal = normal == null ? List.of() : List.copyOf(normal);
    rare = rare == null ? List.of() : List.copyOf(rare);
    lootBag = lootBag == null ? List.of() : List.copyOf(lootBag);
    rareChance = Math.max(0, rareChance);
    lootBagChance = Math.max(0, lootBagChance);
    pools = pools == null ? RarityPools.EMPTY : pools;
  }

  public static Codec<FillSettings> codec(RewardFormat format, Consumer<String> problems) {
    MapCodec<FillSettings> fields =
        RecordCodecBuilder.mapCodec(
            instance ->
                instance
                    .group(
                        LenientCodecs.strictOptionalField("enabled", LenientCodecs.FLAG, true)
                            .forGetter(fill -> true),
                        LenientCodecs.strictOptionalField("mode", LenientCodecs.TEXT)
                            .forGetter(fill -> Optional.of(fill.mode().id())),
                        format
                            .entries("fill.normal", problems)
                            .optionalFieldOf("normal")
                            .forGetter(fill -> fill.ifUnweighted(fill.normal())),
                        format
                            .entries("fill.rare", problems)
                            .optionalFieldOf("rare")
                            .forGetter(fill -> fill.ifUnweighted(fill.rare())),
                        LenientCodecs.strictOptionalField("rare_chance", LenientCodecs.NUMBER)
                            .forGetter(fill -> fill.ifUnweighted(fill.rareChance())),
                        format
                            .entries("fill.loot_bag", problems)
                            .optionalFieldOf("loot_bag")
                            .forGetter(fill -> fill.ifUnweighted(fill.lootBag())),
                        LenientCodecs.strictOptionalField("loot_bag_chance", LenientCodecs.NUMBER)
                            .forGetter(fill -> fill.ifUnweighted(fill.lootBagChance())),
                        RarityPools.mapCodec(format, problems).forGetter(FillSettings::pools))
                    .apply(
                        instance,
                        (enabled,
                            mode,
                            normal,
                            rare,
                            rareChance,
                            lootBag,
                            lootBagChance,
                            pools) -> {
                          Mode fillMode =
                              enabled ? Mode.parse(mode.orElse(null), Mode.RANDOM) : Mode.NONE;
                          if (fillMode == Mode.WEIGHTED && pools.pools().isEmpty()) {
                            problems.accept("Weighted fill has no \"pools\" rewards defined.");
                          }
                          return new FillSettings(
                              fillMode,
                              normal.orElse(List.of()),
                              rare.orElse(List.of()),
                              rareChance.orElse(DEFAULT_RARE_CHANCE),
                              lootBag.orElse(List.of()),
                              lootBagChance.orElse(DEFAULT_LOOT_BAG_CHANCE),
                              pools);
                        }));
    return LenientCodecs.inFieldOrder(fields).codec();
  }

  private <A> Optional<A> ifUnweighted(A value) {
    return this.mode == Mode.WEIGHTED ? Optional.empty() : Optional.of(value);
  }

  public enum Mode {
    NONE,
    RANDOM,
    REPEAT,
    WEIGHTED;

    private final String serializedName = this.name().toLowerCase(Locale.ROOT);

    public static Mode parse(String value, Mode fallback) {
      return LenientEnums.parse(Mode.class, value, fallback);
    }

    public String id() {
      return this.serializedName;
    }
  }
}
