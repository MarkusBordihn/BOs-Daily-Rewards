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

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.markusbordihn.dailyrewards.core.storage.LenientCodecs;
import de.markusbordihn.dailyrewards.data.rewards.PendingReward;
import de.markusbordihn.dailyrewards.data.rewards.StoredItem;
import java.util.List;

public record TrackState(
    String periodKey,
    String lastRewardDate,
    int streak,
    int bestStreak,
    int totalDays,
    int cycles,
    List<Integer> rewardedDays,
    List<PendingReward> pending) {

  public static final TrackState EMPTY = new TrackState("", "", 0, 0, 0, 0, List.of(), List.of());

  public TrackState {
    periodKey = periodKey == null ? "" : periodKey;
    lastRewardDate = lastRewardDate == null ? "" : lastRewardDate;
    streak = Math.max(0, streak);
    bestStreak = Math.max(streak, bestStreak);
    totalDays = Math.max(0, totalDays);
    cycles = Math.max(0, cycles);
    rewardedDays =
        rewardedDays == null ? List.of() : rewardedDays.stream().distinct().sorted().toList();
    pending = pending == null ? List.of() : List.copyOf(pending);
  }

  public static Codec<TrackState> codec(Codec<StoredItem> itemCodec) {
    return RecordCodecBuilder.create(
        instance ->
            instance
                .group(
                    Codec.STRING.optionalFieldOf("Period", "").forGetter(TrackState::periodKey),
                    Codec.STRING
                        .optionalFieldOf("LastRewardDate", "")
                        .forGetter(TrackState::lastRewardDate),
                    Codec.INT.optionalFieldOf("Streak", 0).forGetter(TrackState::streak),
                    Codec.INT.optionalFieldOf("BestStreak", 0).forGetter(TrackState::bestStreak),
                    Codec.INT.optionalFieldOf("TotalDays", 0).forGetter(TrackState::totalDays),
                    Codec.INT.optionalFieldOf("Cycles", 0).forGetter(TrackState::cycles),
                    LenientCodecs.list(Codec.INT)
                        .optionalFieldOf("RewardedDays", List.of())
                        .forGetter(TrackState::rewardedDays),
                    LenientCodecs.list(PendingReward.codec(itemCodec))
                        .optionalFieldOf("Pending", List.of())
                        .forGetter(TrackState::pending))
                .apply(instance, TrackState::new));
  }

  public TrackState withPeriodKey(String periodKey) {
    return new TrackState(
        periodKey,
        this.lastRewardDate,
        this.streak,
        this.bestStreak,
        this.totalDays,
        this.cycles,
        this.rewardedDays,
        this.pending);
  }

  public TrackState withLastRewardDate(String lastRewardDate) {
    return new TrackState(
        this.periodKey,
        lastRewardDate,
        this.streak,
        this.bestStreak,
        this.totalDays,
        this.cycles,
        this.rewardedDays,
        this.pending);
  }

  public TrackState withStreak(int streak) {
    return new TrackState(
        this.periodKey,
        this.lastRewardDate,
        streak,
        this.bestStreak,
        this.totalDays,
        this.cycles,
        this.rewardedDays,
        this.pending);
  }

  public TrackState withBestStreak(int bestStreak) {
    return new TrackState(
        this.periodKey,
        this.lastRewardDate,
        this.streak,
        bestStreak,
        this.totalDays,
        this.cycles,
        this.rewardedDays,
        this.pending);
  }

  public TrackState withTotalDays(int totalDays) {
    return new TrackState(
        this.periodKey,
        this.lastRewardDate,
        this.streak,
        this.bestStreak,
        totalDays,
        this.cycles,
        this.rewardedDays,
        this.pending);
  }

  public TrackState withCycles(int cycles) {
    return new TrackState(
        this.periodKey,
        this.lastRewardDate,
        this.streak,
        this.bestStreak,
        this.totalDays,
        cycles,
        this.rewardedDays,
        this.pending);
  }

  public TrackState withRewardedDays(List<Integer> rewardedDays) {
    return new TrackState(
        this.periodKey,
        this.lastRewardDate,
        this.streak,
        this.bestStreak,
        this.totalDays,
        this.cycles,
        rewardedDays,
        this.pending);
  }

  public TrackState withPending(List<PendingReward> pending) {
    return new TrackState(
        this.periodKey,
        this.lastRewardDate,
        this.streak,
        this.bestStreak,
        this.totalDays,
        this.cycles,
        this.rewardedDays,
        pending);
  }
}
