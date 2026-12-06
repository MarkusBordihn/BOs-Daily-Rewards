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

package de.markusbordihn.dailyrewards.data.track;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.RecordBuilder;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.markusbordihn.dailyrewards.core.FillSettings;
import de.markusbordihn.dailyrewards.data.rewards.RewardDay;
import de.markusbordihn.dailyrewards.core.storage.LenientCodecs;
import de.markusbordihn.dailyrewards.core.storage.RewardFormat;
import java.time.Month;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

public record TrackRewards(
    List<RewardDay> days,
    Map<Integer, List<RewardDay>> months,
    Map<Integer, List<String>> monthPlayers,
    int cycleLength,
    Map<Integer, RewardDay> milestones,
    FillSettings fill) {

  public static final int DEFAULT_CYCLE_LENGTH = 7;
  public static final TrackRewards EMPTY =
      new TrackRewards(
          List.of(), Map.of(), Map.of(), DEFAULT_CYCLE_LENGTH, Map.of(), FillSettings.NONE);

  private static final String REWARDS_KEY = "rewards";
  private static final String PLAYERS_KEY = "players";

  public TrackRewards {
    days = List.copyOf(days);
    months = copyOf(months);
    monthPlayers = copyOf(monthPlayers);
    cycleLength = Math.max(1, Math.min(TrackDefinition.MAX_DAYS, cycleLength));
    milestones = Collections.unmodifiableMap(new LinkedHashMap<>(milestones));
    fill = fill == null ? FillSettings.NONE : fill;
  }

  public static MapCodec<TrackRewards> mapCodec(
      TrackType type, RewardFormat format, Consumer<String> problems) {
    Codec<Map<Integer, RewardDay>> milestones = milestonesCodec(format, problems);
    return RecordCodecBuilder.mapCodec(
        instance ->
            instance
                .group(
                    format
                        .days("days", problems)
                        .optionalFieldOf("days")
                        .forGetter(rewards -> rewards.encodedDays(type)),
                    LenientCodecs.strictOptionalField(
                            "months",
                            LenientCodecs.mapOrDefault(monthsCodec(format, problems), Months.EMPTY))
                        .forGetter(
                            rewards ->
                                type == TrackType.MONTHLY && rewards.encodedDays(type).isEmpty()
                                    ? Optional.of(
                                        new Months(rewards.months(), rewards.monthPlayers()))
                                    : Optional.empty()),
                    LenientCodecs.strictOptionalField("cycle_length", LenientCodecs.NUMBER)
                        .forGetter(
                            rewards ->
                                type == TrackType.MONTHLY
                                        || rewards.cycleLength()
                                            == defaultCycleLength(rewards.days())
                                    ? Optional.empty()
                                    : Optional.of(rewards.cycleLength())),
                    LenientCodecs.strictOptionalField(
                            "milestones",
                            type == TrackType.ONCE
                                ? unsupportedMilestonesCodec(milestones, problems)
                                : LenientCodecs.mapOrDefault(milestones, Map.of()))
                        .forGetter(
                            rewards ->
                                rewards.milestones().isEmpty()
                                    ? Optional.empty()
                                    : Optional.of(rewards.milestones())),
                    LenientCodecs.strictOptionalField(
                            "fill",
                            LenientCodecs.mapOrDefault(
                                FillSettings.codec(format, problems), FillSettings.NONE))
                        .forGetter(
                            rewards ->
                                rewards.fill().mode() == FillSettings.Mode.NONE
                                    ? Optional.empty()
                                    : Optional.of(rewards.fill())))
                .apply(
                    instance,
                    (days, months, cycleLength, milestoneDays, fill) -> {
                      List<RewardDay> dayList = days.orElse(List.of());
                      Map<Integer, List<RewardDay>> monthDays =
                          months.orElse(Months.EMPTY).days();
                      if (type == TrackType.MONTHLY && !dayList.isEmpty()) {
                        monthDays = new LinkedHashMap<>(monthDays);
                        for (int month = 1; month <= 12; month++) {
                          monthDays.putIfAbsent(month, dayList);
                        }
                      }
                      FillSettings fillSettings = fill.orElse(FillSettings.NONE);
                      if (type != TrackType.MONTHLY
                          && dayList.isEmpty()
                          && fillSettings.mode() == FillSettings.Mode.NONE) {
                        problems.accept("Track has no \"days\" rewards defined.");
                      }
                      return new TrackRewards(
                          dayList,
                          monthDays,
                          months.orElse(Months.EMPTY).players(),
                          cycleLength.orElse(defaultCycleLength(dayList)),
                          milestoneDays.orElse(Map.of()),
                          fillSettings);
                    }));
  }

  public static int parseMonth(String value) {
    if (value == null) {
      return -1;
    }
    String text = value.trim().toLowerCase(Locale.ROOT);
    try {
      int month = Integer.parseInt(text);
      return month >= 1 && month <= 12 ? month : -1;
    } catch (NumberFormatException exception) {
      for (Month month : Month.values()) {
        String name = month.name().toLowerCase(Locale.ROOT);
        if (name.equals(text) || (text.length() >= 3 && name.startsWith(text))) {
          return month.getValue();
        }
      }
    }
    return -1;
  }

  private static int defaultCycleLength(List<RewardDay> days) {
    return days.isEmpty() ? DEFAULT_CYCLE_LENGTH : days.size();
  }

  private static <V> Map<Integer, List<V>> copyOf(Map<Integer, List<V>> values) {
    Map<Integer, List<V>> result = new LinkedHashMap<>();
    values.forEach((key, list) -> result.put(key, List.copyOf(list)));
    return Collections.unmodifiableMap(result);
  }

  private static Codec<Months> monthsCodec(RewardFormat format, Consumer<String> problems) {
    return new Codec<>() {
      @Override
      public <T> DataResult<Pair<Months, T>> decode(DynamicOps<T> ops, T input) {
        Map<Integer, List<RewardDay>> months = new LinkedHashMap<>();
        Map<Integer, List<String>> monthPlayers = new LinkedHashMap<>();
        for (Pair<T, T> entry : ops.getMapValues(input).result().orElseThrow().toList()) {
          String key = ops.getStringValue(entry.getFirst()).result().orElse("");
          int month = parseMonth(key);
          if (month < 1) {
            problems.accept("Unknown month \"" + key + "\", use 1-12 or january-december.");
            continue;
          }

          Codec<List<RewardDay>> days = format.days("months." + key, problems);
          Optional<MapLike<T>> monthObject =
              entry.getSecond() == null ? Optional.empty() : ops.getMap(entry.getSecond()).result();
          if (monthObject.isEmpty()) {
            months.put(month, parseDays(ops, days, entry.getSecond()));
            continue;
          }

          months.put(month, parseDays(ops, days, monthObject.get().get(REWARDS_KEY)));
          T playersValue = monthObject.get().get(PLAYERS_KEY);
          if (playersValue != null) {
            DataResult<List<String>> players = LenientCodecs.TEXT_LIST.parse(ops, playersValue);
            if (players.error().isPresent()) {
              return DataResult.error(players.error().get()::message);
            }
            if (!players.result().get().isEmpty()) {
              monthPlayers.put(month, players.result().get());
            }
          }
        }
        return DataResult.success(Pair.of(new Months(months, monthPlayers), input));
      }

      @Override
      public <T> DataResult<T> encode(Months input, DynamicOps<T> ops, T prefix) {
        Codec<List<RewardDay>> days = format.day().listOf();
        RecordBuilder<T> builder = ops.mapBuilder();
        for (int month = 1; month <= 12; month++) {
          List<RewardDay> rewards = input.days().getOrDefault(month, List.of());
          List<String> players = input.players().getOrDefault(month, List.of());
          if (rewards.isEmpty() && players.isEmpty()) {
            continue;
          }

          String key = Month.of(month).name().toLowerCase(Locale.ROOT);
          if (players.isEmpty()) {
            builder.add(key, days.encodeStart(ops, rewards));
          } else {
            builder.add(
                key,
                ops.mapBuilder()
                    .add(REWARDS_KEY, days.encodeStart(ops, rewards))
                    .add(PLAYERS_KEY, LenientCodecs.TEXT_LIST.encodeStart(ops, players))
                    .build(ops.empty()));
          }
        }
        return builder.build(prefix);
      }
    };
  }

  private static <T> List<RewardDay> parseDays(
      DynamicOps<T> ops, Codec<List<RewardDay>> days, T value) {
    return value == null ? List.of() : days.parse(ops, value).result().orElse(List.of());
  }

  private static Codec<Map<Integer, RewardDay>> milestonesCodec(
      RewardFormat format, Consumer<String> problems) {
    return new Codec<>() {
      @Override
      public <T> DataResult<Pair<Map<Integer, RewardDay>, T>> decode(DynamicOps<T> ops, T input) {
        Map<Integer, RewardDay> milestones = new LinkedHashMap<>();
        for (Pair<T, T> entry : ops.getMapValues(input).result().orElseThrow().toList()) {
          String key = ops.getStringValue(entry.getFirst()).result().orElse("");
          int day;
          try {
            day = Integer.parseInt(key.trim());
          } catch (NumberFormatException exception) {
            problems.accept("Invalid milestone \"" + key + "\": " + exception.getMessage());
            continue;
          }
          if (entry.getSecond() == null) {
            milestones.put(day, RewardDay.EMPTY);
            continue;
          }
          Optional<RewardDay> rewards =
              format
                  .day()
                  .parse(ops, entry.getSecond())
                  .resultOrPartial(
                      error -> problems.accept("Invalid milestone \"" + key + "\": " + error));
          if (rewards.isPresent()) {
            milestones.put(day, rewards.get());
          }
        }
        return DataResult.success(Pair.of(milestones, input));
      }

      @Override
      public <T> DataResult<T> encode(Map<Integer, RewardDay> input, DynamicOps<T> ops, T prefix) {
        RecordBuilder<T> builder = ops.mapBuilder();
        input.forEach(
            (day, rewards) ->
                builder.add(String.valueOf(day), format.day().encodeStart(ops, rewards)));
        return builder.build(prefix);
      }
    };
  }

  private static Codec<Map<Integer, RewardDay>> unsupportedMilestonesCodec(
      Codec<Map<Integer, RewardDay>> milestones, Consumer<String> problems) {
    return new Codec<>() {
      @Override
      public <T> DataResult<Pair<Map<Integer, RewardDay>, T>> decode(DynamicOps<T> ops, T input) {
        problems.accept("Milestones are not supported for once tracks and will be ignored.");
        return DataResult.success(Pair.of(Map.of(), input));
      }

      @Override
      public <T> DataResult<T> encode(Map<Integer, RewardDay> input, DynamicOps<T> ops, T prefix) {
        return milestones.encode(input, ops, prefix);
      }
    };
  }

  private Optional<List<RewardDay>> encodedDays(TrackType type) {
    if (type != TrackType.MONTHLY) {
      return this.days.isEmpty() ? Optional.empty() : Optional.of(this.days);
    }

    List<RewardDay> first = this.months.get(1);
    if (first == null || first.isEmpty() || !this.monthPlayers.isEmpty()) {
      return Optional.empty();
    }
    for (int month = 2; month <= 12; month++) {
      if (!first.equals(this.months.get(month))) {
        return Optional.empty();
      }
    }
    return Optional.of(first);
  }

  public TrackRewards withDays(List<RewardDay> days) {
    return new TrackRewards(
        days, this.months, this.monthPlayers, this.cycleLength, this.milestones, this.fill);
  }

  public TrackRewards withMonth(int month, List<RewardDay> days) {
    Map<Integer, List<RewardDay>> updatedMonths = new LinkedHashMap<>(this.months);
    updatedMonths.put(month, days);
    return new TrackRewards(
        this.days, updatedMonths, this.monthPlayers, this.cycleLength, this.milestones, this.fill);
  }

  public TrackRewards withMonthPlayers(int month, List<String> players) {
    Map<Integer, List<String>> updatedMonthPlayers = new LinkedHashMap<>(this.monthPlayers);
    if (players.isEmpty()) {
      updatedMonthPlayers.remove(month);
    } else {
      updatedMonthPlayers.put(month, players);
    }
    return new TrackRewards(
        this.days, this.months, updatedMonthPlayers, this.cycleLength, this.milestones, this.fill);
  }

  public TrackRewards withCycleLength(int cycleLength) {
    return new TrackRewards(
        this.days, this.months, this.monthPlayers, cycleLength, this.milestones, this.fill);
  }

  private record Months(Map<Integer, List<RewardDay>> days, Map<Integer, List<String>> players) {
    private static final Months EMPTY = new Months(Map.of(), Map.of());
  }
}
