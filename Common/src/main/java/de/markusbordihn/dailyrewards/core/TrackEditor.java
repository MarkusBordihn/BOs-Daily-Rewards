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

import de.markusbordihn.dailyrewards.data.rewards.RewardDay;
import de.markusbordihn.dailyrewards.data.rewards.RewardEntry;
import de.markusbordihn.dailyrewards.data.rewards.RewardType;
import de.markusbordihn.dailyrewards.data.track.TrackDefinition;
import de.markusbordihn.dailyrewards.data.track.TrackRewards;
import de.markusbordihn.dailyrewards.data.track.TrackType;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.UnaryOperator;

public class TrackEditor {

  private TrackEditor() {}

  public static TrackDefinition setDay(
      TrackDefinition track, int month, int dayIndex, RewardDay value) {
    if (dayIndex < 0 || dayIndex >= TrackDefinition.MAX_DAYS) {
      throw new IllegalArgumentException("Invalid day " + (dayIndex + 1));
    }
    RewardDay day = value == null ? RewardDay.EMPTY : value;
    TrackRewards rewards = track.rewards();
    if (track.type() == TrackType.MONTHLY) {
      if (month < 1 || month > 12) {
        throw new IllegalArgumentException("Invalid month " + month);
      }
      return track.withRewards(
          rewards.withMonth(
              month,
              changeList(track, rewards.months().getOrDefault(month, List.of()), dayIndex, day)));
    }
    TrackRewards changed = rewards.withDays(changeList(track, rewards.days(), dayIndex, day));
    // A new day after the end of the cycle extends the cycle, clearing a day never shortens it.
    if (dayIndex + 1 > rewards.cycleLength()) {
      changed = changed.withCycleLength(dayIndex + 1);
    }
    return track.withRewards(changed);
  }

  public static RewardDay baseDay(TrackDefinition track, int month, int dayIndex) {
    List<RewardDay> days = TrackLogic.baseRewards(track, month);
    if (dayIndex < 0) {
      return RewardDay.EMPTY;
    }

    if (dayIndex < days.size()) {
      return days.get(dayIndex);
    }
    if (track.rewards().fill().mode() == FillSettings.Mode.REPEAT && !days.isEmpty()) {
      return days.get(dayIndex % days.size());
    }
    return RewardDay.EMPTY;
  }

  public static TrackDefinition addOrMergeEntry(
      TrackDefinition track, int month, int dayIndex, RewardEntry entry) {
    List<RewardEntry> entries = new ArrayList<>(baseDay(track, month, dayIndex).entries());
    for (int index = 0; index < entries.size(); index++) {
      RewardEntry existing = entries.get(index);
      if (isSameItem(existing, entry)) {
        entries.set(index, existing.withCount(existing.count() + entry.count()));
        return setDay(track, month, dayIndex, new RewardDay(entries));
      }
    }
    entries.add(entry);
    return setDay(track, month, dayIndex, new RewardDay(entries));
  }

  public static TrackDefinition replaceEntry(
      TrackDefinition track, int month, int dayIndex, int entryIndex, RewardEntry entry) {
    List<RewardEntry> entries = new ArrayList<>(baseDay(track, month, dayIndex).entries());
    checkEntryIndex(entries, entryIndex);
    entries.set(entryIndex, entry);
    return setDay(track, month, dayIndex, new RewardDay(entries));
  }

  public static TrackDefinition removeEntry(
      TrackDefinition track, int month, int dayIndex, int entryIndex) {
    List<RewardEntry> entries = new ArrayList<>(baseDay(track, month, dayIndex).entries());
    checkEntryIndex(entries, entryIndex);
    entries.remove(entryIndex);
    return setDay(track, month, dayIndex, new RewardDay(entries));
  }

  private static void checkEntryIndex(List<RewardEntry> entries, int entryIndex) {
    if (entryIndex < 0 || entryIndex >= entries.size()) {
      throw new IllegalArgumentException("Invalid reward " + (entryIndex + 1));
    }
  }

  private static boolean isSameItem(RewardEntry existing, RewardEntry entry) {
    return existing.type() == RewardType.ITEM
        && entry.type() == RewardType.ITEM
        && existing.id().equals(entry.id())
        && Objects.equals(existing.components(), entry.components())
        && Objects.equals(existing.name(), entry.name())
        && existing.rarity() == entry.rarity();
  }

  private static List<RewardDay> changeList(
      TrackDefinition track, List<RewardDay> days, int dayIndex, RewardDay day) {
    List<RewardDay> result = new ArrayList<>(days);
    // Days before the new day keep the rewards they had before: repeated rewards are written out,
    // empty days are filled again by random fill (see TrackLogic#plan).
    boolean repeat = track.rewards().fill().mode() == FillSettings.Mode.REPEAT && !days.isEmpty();
    while (result.size() <= dayIndex) {
      result.add(repeat ? days.get(result.size() % days.size()) : RewardDay.EMPTY);
    }
    result.set(dayIndex, day);
    // Trailing empty days are the default anyway.
    while (!result.isEmpty() && result.get(result.size() - 1).isEmpty()) {
      result.remove(result.size() - 1);
    }
    return result;
  }

  // Month specific player lists (5.x special users) get the player as well.
  public static TrackDefinition addPlayer(TrackDefinition track, String player) {
    return changePlayers(track, players -> withPlayer(players, player));
  }

  public static TrackDefinition removePlayer(TrackDefinition track, String player) {
    return changePlayers(track, players -> withoutPlayer(players, player));
  }

  public static TrackDefinition clearPlayers(TrackDefinition track) {
    return changePlayers(track, players -> List.of());
  }

  private static TrackDefinition changePlayers(
      TrackDefinition track, UnaryOperator<List<String>> change) {
    TrackRewards rewards = track.rewards();
    for (Map.Entry<Integer, List<String>> monthPlayers : rewards.monthPlayers().entrySet()) {
      rewards =
          rewards.withMonthPlayers(monthPlayers.getKey(), change.apply(monthPlayers.getValue()));
    }
    return track.withPlayers(change.apply(track.players())).withRewards(rewards);
  }

  private static List<String> withPlayer(List<String> players, String player) {
    List<String> result = new ArrayList<>(players);
    if (result.stream().noneMatch(entry -> entry.equalsIgnoreCase(player))) {
      result.add(player);
    }
    return result;
  }

  private static List<String> withoutPlayer(List<String> players, String player) {
    List<String> result = new ArrayList<>(players);
    result.removeIf(entry -> entry.equalsIgnoreCase(player));
    return result;
  }
}
