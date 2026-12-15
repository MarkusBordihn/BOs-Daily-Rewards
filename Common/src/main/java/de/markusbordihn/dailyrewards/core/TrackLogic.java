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

import de.markusbordihn.dailyrewards.data.rewards.PendingReward;
import de.markusbordihn.dailyrewards.data.rewards.RewardDay;
import de.markusbordihn.dailyrewards.data.rewards.RewardEntry;
import de.markusbordihn.dailyrewards.data.track.DayState;
import de.markusbordihn.dailyrewards.data.track.DisabledPeriod;
import de.markusbordihn.dailyrewards.data.track.MissedDayPolicy;
import de.markusbordihn.dailyrewards.data.track.TrackDefinition;
import de.markusbordihn.dailyrewards.data.track.TrackState;
import de.markusbordihn.dailyrewards.data.track.TrackType;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.time.temporal.IsoFields;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

public class TrackLogic {

  public static final String MILESTONE_PERIOD_PREFIX = "milestone:";
  public static final String ONCE_PERIOD_KEY = "once";
  private static final String ARCHIVED_PERIOD_SEPARATOR = "~";

  private TrackLogic() {}

  public static List<RewardDay> baseRewards(TrackDefinition track, int month) {
    if (track.type() == TrackType.MONTHLY) {
      return track.rewards().months().getOrDefault(month, List.of());
    }
    return track.rewards().days();
  }

  public static List<String> playersFor(TrackDefinition track, int month) {
    return track.rewards().monthPlayers().getOrDefault(month, track.players());
  }

  public static boolean isActive(TrackDefinition track, LocalDate date) {
    if (!track.enabled()) {
      return false;
    }
    if (track.type() == TrackType.EVENT) {
      return track.eventWindow() != null && track.eventWindow().contains(date);
    }
    return true;
  }

  public static String periodKey(TrackDefinition track, LocalDate date) {
    return switch (track.type()) {
      case MONTHLY -> YearMonth.from(date).toString();
      case WEEKLY ->
          String.format(
              "%d-W%02d",
              date.get(IsoFields.WEEK_BASED_YEAR), date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR));
      case STREAK -> "streak";
      case EVENT ->
          track.eventWindow() == null || !track.eventWindow().contains(date)
              ? "event"
              : "event-" + track.eventWindow().getStartDate(date);
      case ONCE -> ONCE_PERIOD_KEY;
    };
  }

  public static int periodLength(TrackDefinition track, LocalDate date) {
    return switch (track.type()) {
      case MONTHLY -> date.lengthOfMonth();
      case WEEKLY -> 7;
      case STREAK -> track.rewards().cycleLength();
      case EVENT -> {
        EventWindow eventWindow = track.eventWindow();
        if (eventWindow == null || !eventWindow.contains(date)) {
          yield Math.max(1, track.rewards().days().size());
        }
        yield (int)
                ChronoUnit.DAYS.between(
                    eventWindow.getStartDate(date), eventWindow.getEndDate(date))
            + 1;
      }
      case ONCE -> Math.max(1, track.rewards().days().size());
    };
  }

  public static int calendarIndex(TrackDefinition track, LocalDate date) {
    return switch (track.type()) {
      case MONTHLY -> date.getDayOfMonth() - 1;
      case WEEKLY -> date.getDayOfWeek().getValue() - 1;
      case STREAK, ONCE -> -1;
      case EVENT ->
          track.eventWindow() == null || !track.eventWindow().contains(date)
              ? -1
              : (int) ChronoUnit.DAYS.between(track.eventWindow().getStartDate(date), date);
    };
  }

  public static List<RewardDay> plan(TrackDefinition track, LocalDate date, long seed) {
    return plan(track, date, seed, Integer.MAX_VALUE);
  }

  public static List<RewardDay> plan(
      TrackDefinition track, LocalDate date, long seed, int unlockedDays) {
    int length = periodLength(track, date);
    List<RewardDay> base = new ArrayList<>(baseRewards(track, date.getMonthValue()));
    String periodKey = periodKey(track, date);
    Random random = new Random(seed * 31L + track.id().hashCode() * 17L + periodKey.hashCode());
    FillSettings fill = track.rewards().fill();
    List<RewardDay> result;

    if (base.size() >= length) {
      result = new ArrayList<>(base.subList(0, length));
    } else if (fill.mode() == FillSettings.Mode.REPEAT && !base.isEmpty()) {
      result = new ArrayList<>(length);
      for (int day = 0; day < length; day++) {
        result.add(base.get(day % base.size()));
      }
    } else if (fill.mode() == FillSettings.Mode.RANDOM) {
      result = new ArrayList<>(base);
      while (result.size() < length) {
        result.add(RewardDay.EMPTY);
      }
      Set<RewardEntry> rareDuplicates = new HashSet<>();
      Set<RewardEntry> lootBagDuplicates = new HashSet<>();
      int rareChance = fill.rare().isEmpty() ? 0 : fill.rareChance();
      int lootBagChance = fill.lootBag().isEmpty() ? 0 : fill.lootBagChance();
      // Empty days are filled, so a single day set in game does not remove the fill items of the
      // days before it. Use skip_day for days without reward.
      for (int dayIndex = 0; dayIndex < length; dayIndex++) {
        if (!result.get(dayIndex).isEmpty()) {
          continue;
        }
        RewardEntry fillEntry = null;
        if (rareChance > 0 && random.nextInt(rareChance) == 0) {
          RewardEntry candidate = fill.rare().get(random.nextInt(fill.rare().size()));
          if (rareDuplicates.add(candidate)) {
            fillEntry = candidate;
          }
        } else if (lootBagChance > 0 && random.nextInt(lootBagChance) == 0) {
          RewardEntry candidate = fill.lootBag().get(random.nextInt(fill.lootBag().size()));
          if (lootBagDuplicates.add(candidate)) {
            fillEntry = candidate;
          }
        }
        if (fillEntry == null && !fill.normal().isEmpty()) {
          fillEntry = fill.normal().get(random.nextInt(fill.normal().size()));
        }
        result.set(dayIndex, fillEntry == null ? RewardDay.EMPTY : RewardDay.of(fillEntry));
      }
    } else if (fill.mode() == FillSettings.Mode.WEIGHTED) {
      result = new ArrayList<>(base);
      while (result.size() < length) {
        result.add(RewardDay.EMPTY);
      }
      for (int dayIndex = 0; dayIndex < length; dayIndex++) {
        if (result.get(dayIndex).isEmpty()) {
          result.set(
              dayIndex,
              fill.pools().roll(random, unlockedDays).map(RewardDay::of).orElse(RewardDay.EMPTY));
        }
      }
    } else {
      result = new ArrayList<>(base);
      while (result.size() < length) {
        result.add(RewardDay.EMPTY);
      }
    }

    if (track.shuffle()) {
      Collections.shuffle(result, random);
    }
    return result;
  }

  public static TrackState rollover(TrackDefinition track, TrackState state, LocalDate date) {
    String periodKey = periodKey(track, date);
    if (periodKey.equals(state.periodKey())) {
      return state;
    }

    return state.withPeriodKey(periodKey).withRewardedDays(List.of());
  }

  public static boolean isStreakBroken(TrackDefinition track, TrackState state, LocalDate date) {
    if (state.lastRewardDate().isEmpty()) {
      return false;
    }

    LocalDate day;
    try {
      day = LocalDate.parse(state.lastRewardDate()).plusDays(1);
    } catch (RuntimeException exception) {
      return true;
    }
    while (day.isBefore(date)) {
      DisabledPeriod period = disabledPeriodOn(track, day);
      if (period == null) {
        return true;
      }
      if (period.isOpen()) {
        return false;
      }
      day = period.lastDay().plusDays(1);
    }
    return false;
  }

  private static DisabledPeriod disabledPeriodOn(TrackDefinition track, LocalDate date) {
    for (DisabledPeriod period : track.disabledPeriods()) {
      if (!date.isBefore(period.firstDay()) && !date.isAfter(period.lastDay())) {
        return period;
      }
    }
    return null;
  }

  public static List<DisabledPeriod> recordEnabledState(
      List<DisabledPeriod> periods, boolean enabled, LocalDate today) {
    DisabledPeriod openPeriod =
        periods.stream().filter(DisabledPeriod::isOpen).findFirst().orElse(null);
    if (enabled == (openPeriod == null)) {
      return periods;
    }

    List<DisabledPeriod> updated = new ArrayList<>(periods);
    if (openPeriod == null) {
      updated.add(new DisabledPeriod(today, DisabledPeriod.STILL_DISABLED));
      return updated;
    }
    updated.remove(openPeriod);
    if (!today.isBefore(openPeriod.firstDay())) {
      updated.add(new DisabledPeriod(openPeriod.firstDay(), today));
    }
    return updated;
  }

  // A last reward date after the date counts as well (changed time zone or reset hour).
  public static boolean wasRewardedOn(TrackState state, LocalDate date) {
    if (state.lastRewardDate().isEmpty()) {
      return false;
    }

    try {
      return !LocalDate.parse(state.lastRewardDate()).isBefore(date);
    } catch (RuntimeException exception) {
      return false;
    }
  }

  public static TrackState withLastRewardDateCappedAt(TrackState state, LocalDate latestDate) {
    if (!wasRewardedOn(state, latestDate.plusDays(1))) {
      return state;
    }

    return state.withLastRewardDate(latestDate.toString());
  }

  public static TrackState withoutPendingOfPeriod(TrackState state, String periodKey) {
    return state.withPending(
        state.pending().stream()
            .filter(pendingReward -> !pendingReward.period().equals(periodKey))
            .toList());
  }

  public static int nextIndex(TrackDefinition track, TrackState state, LocalDate date) {
    if (!isActive(track, date) || wasRewardedOn(state, date) || isComplete(track, state, date)) {
      return -1;
    }
    int length = periodLength(track, date);
    Set<Integer> rewarded = rewardedDaysInPeriod(track, state, date);

    if (track.missedDays() == MissedDayPolicy.CALENDAR) {
      int index = calendarIndex(track, date);
      if (index < 0) {
        index = rewarded.size();
      }
      return index < length && !rewarded.contains(index) ? index : -1;
    }
    if (track.missedDays() == MissedDayPolicy.RESET && isStreakBroken(track, state, date)) {
      return 0;
    }
    if (track.type() == TrackType.STREAK && rewarded.size() >= length) {
      return 0;
    }
    int index = 0;
    while (rewarded.contains(index)) {
      index++;
    }
    return index < length ? index : -1;
  }

  public static GrantResult grant(
      TrackDefinition track, TrackState state, LocalDate date, List<RewardDay> plan) {
    TrackState current = rollover(track, state, date);
    int index = nextIndex(track, current, date);
    if (index < 0 || index >= plan.size()) {
      return null;
    }

    boolean broken = isStreakBroken(track, current, date);
    if (track.missedDays() == MissedDayPolicy.RESET && broken) {
      current = archivePending(current).withRewardedDays(List.of());
    }
    if (track.type() == TrackType.STREAK && current.rewardedDays().size() >= plan.size()) {
      current =
          archivePending(current).withRewardedDays(List.of()).withCycles(current.cycles() + 1);
    }

    boolean continued =
        !current.lastRewardDate().isEmpty() && !broken && !wasRewardedOn(current, date);
    int streak = continued ? current.streak() + 1 : 1;
    List<Integer> rewardedDays = new ArrayList<>(current.rewardedDays());
    rewardedDays.add(index);
    List<PendingReward> pending = new ArrayList<>(current.pending());
    RewardDay day = plan.get(index);
    if (day.hasClaimableEntries()) {
      pending.add(new PendingReward(current.periodKey(), index, day.claimableEntries()));
    }
    RewardDay milestone = track.rewards().milestones().get(streak);
    if (milestone != null && milestone.hasClaimableEntries()) {
      pending.add(
          new PendingReward(
              MILESTONE_PERIOD_PREFIX + streak, streak, milestone.claimableEntries()));
    }
    TrackState granted =
        current
            .withStreak(streak)
            .withTotalDays(current.totalDays() + 1)
            .withLastRewardDate(date.toString())
            .withRewardedDays(rewardedDays)
            .withPending(pending);
    return new GrantResult(granted, index, day, milestone);
  }

  // Keeps unclaimed rewards of the current period claimable, but detaches them from the day slots
  // before the progress is reset (streak reset or new streak cycle).
  static TrackState archivePending(TrackState state) {
    List<PendingReward> pending = new ArrayList<>(state.pending().size());
    for (PendingReward pendingReward : state.pending()) {
      if (pendingReward.period().equals(state.periodKey())) {
        pending.add(pendingReward.withPeriod(pendingReward.period() + ARCHIVED_PERIOD_SEPARATOR + state.totalDays()));
      } else {
        pending.add(pendingReward);
      }
    }
    return state.withPending(pending);
  }

  public static TrackState expireOldPending(TrackState state) {
    return state.withPending(
        state.pending().stream()
            .filter(
                pendingReward ->
                    unarchivedPeriod(pendingReward.period()).equals(state.periodKey())
                        || pendingReward.period().startsWith(MILESTONE_PERIOD_PREFIX))
            .toList());
  }

  private static String unarchivedPeriod(String period) {
    int separatorIndex = period.indexOf(ARCHIVED_PERIOD_SEPARATOR);
    return separatorIndex < 0 ? period : period.substring(0, separatorIndex);
  }

  public static PendingReward findPending(TrackState state, String period, int day) {
    for (PendingReward pendingReward : state.pending()) {
      if (pendingReward.day() == day && pendingReward.period().equals(period)) {
        return pendingReward;
      }
    }
    return null;
  }

  public static int dayNumber(PendingReward pendingReward) {
    if (pendingReward.period().startsWith(MILESTONE_PERIOD_PREFIX)) {
      return pendingReward.day();
    }

    return pendingReward.day() + 1;
  }

  public static Integer milestoneAtDay(
      TrackDefinition track, TrackState state, int dayIndex, LocalDate date) {
    if (track.rewards().milestones().isEmpty() || track.type() != TrackType.STREAK) {
      return null;
    }

    int streak = isStreakBroken(track, state, date) ? 0 : state.streak();
    boolean startsNewCycleOrReset = nextIndex(track, state, date) == 0;
    int rewarded = startsNewCycleOrReset ? 0 : progress(track, state, date);
    int streakAtDay = streak - rewarded + dayIndex + 1;
    if (!track.rewards().milestones().containsKey(streakAtDay)) {
      return null;
    }

    return streakAtDay;
  }

  public static PendingReward findMilestonePending(
      TrackDefinition track, TrackState state, int dayIndex, LocalDate date) {
    Integer milestone = milestoneAtDay(track, state, dayIndex, date);
    if (milestone == null) {
      return null;
    }

    return findPending(state, MILESTONE_PERIOD_PREFIX + milestone, milestone);
  }

  public static boolean isComplete(TrackDefinition track, TrackState state, LocalDate date) {
    return track.type() == TrackType.ONCE
        && rewardedDaysInPeriod(track, state, date).size() >= periodLength(track, date);
  }

  public static boolean isHiddenAsCompleted(
      TrackDefinition track, TrackState state, LocalDate date) {
    return track.hideCompleted()
        && isComplete(track, state, date)
        && state.pending().isEmpty()
        && !wasRewardedOn(state, date);
  }

  // Counts only the days before the current period, so the weighted plan stays stable within it.
  public static int unlockedDays(TrackDefinition track, TrackState state, LocalDate date) {
    return Math.max(0, state.totalDays() - rewardedDaysInPeriod(track, state, date).size());
  }

  private static Set<Integer> rewardedDaysInPeriod(
      TrackDefinition track, TrackState state, LocalDate date) {
    if (!periodKey(track, date).equals(state.periodKey())) {
      return Set.of();
    }

    return Set.copyOf(state.rewardedDays());
  }

  public static List<DayState> dayStates(
      TrackDefinition track, TrackState state, LocalDate date, List<RewardDay> plan) {
    List<DayState> result = new ArrayList<>(plan.size());
    boolean samePeriod = periodKey(track, date).equals(state.periodKey());
    Set<Integer> rewarded = rewardedDaysInPeriod(track, state, date);
    int next = nextIndex(track, state, date);
    boolean resetPending =
        track.missedDays() == MissedDayPolicy.RESET
            && isStreakBroken(track, state, date)
            && !isComplete(track, state, date);
    boolean cycleComplete = track.type() == TrackType.STREAK && rewarded.size() >= plan.size();
    int today = calendarIndex(track, date);

    for (int index = 0; index < plan.size(); index++) {
      RewardDay day = plan.get(index);
      boolean isRewarded =
          rewarded.contains(index) && !resetPending && !(cycleComplete && next >= 0);
      if (isRewarded) {
        if (samePeriod && findPending(state, state.periodKey(), index) != null) {
          result.add(DayState.CLAIMABLE);
        } else if (day.isSkipDay()) {
          result.add(DayState.SKIPPED);
        } else if (day.isEmpty()) {
          result.add(DayState.EMPTY);
        } else {
          result.add(DayState.CLAIMED);
        }
      } else if (index == next) {
        result.add(DayState.TODAY);
      } else if (track.missedDays() == MissedDayPolicy.CALENDAR && today >= 0 && index < today) {
        result.add(DayState.MISSED);
      } else if (day.isEmpty()) {
        result.add(DayState.EMPTY);
      } else if (day.isSkipDay()) {
        result.add(DayState.SKIP);
      } else {
        result.add(track.preview() ? DayState.UPCOMING : DayState.HIDDEN);
      }
    }
    return result;
  }

  public static int progress(TrackDefinition track, TrackState state, LocalDate date) {
    if (!periodKey(track, date).equals(state.periodKey())) {
      return 0;
    }
    if (track.missedDays() == MissedDayPolicy.RESET
        && isStreakBroken(track, state, date)
        && !isComplete(track, state, date)) {
      return 0;
    }

    return state.rewardedDays().size();
  }

  public record GrantResult(TrackState state, int dayIndex, RewardDay day, RewardDay milestone) {}
}
