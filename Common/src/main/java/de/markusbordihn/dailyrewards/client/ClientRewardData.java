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

package de.markusbordihn.dailyrewards.client;

import de.markusbordihn.dailyrewards.data.config.ClassicView;
import de.markusbordihn.dailyrewards.data.config.DateFormat;
import de.markusbordihn.dailyrewards.data.rewards.RewardRarity;
import de.markusbordihn.dailyrewards.data.track.DayState;
import de.markusbordihn.dailyrewards.data.track.MissedDayPolicy;
import de.markusbordihn.dailyrewards.data.track.ScreenStyle;
import de.markusbordihn.dailyrewards.data.track.TrackType;
import de.markusbordihn.dailyrewards.network.NetworkMessages;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public class ClientRewardData {

  private final List<Track> tracks = new ArrayList<>();
  private final List<OlderReward> olderRewards = new ArrayList<>();
  private final String selectedTrack;
  private final boolean allowSwitch;
  private final ScreenStyle forcedStyle;
  private final ScreenStyle testStyle;
  private final ClassicView classicView;
  private final DateFormat dateFormat;
  private final long receivedAt;

  private ClientRewardData(CompoundTag payload, HolderLookup.Provider registries) {
    this.receivedAt = System.currentTimeMillis();
    this.selectedTrack = payload.getStringOr(NetworkMessages.KEY_TRACK, "");
    this.allowSwitch = payload.getBooleanOr(NetworkMessages.KEY_ALLOW_SWITCH, false);
    this.forcedStyle =
        ScreenStyle.parse(payload.getStringOr(NetworkMessages.KEY_FORCED_STYLE, ""), null);
    this.testStyle =
        ScreenStyle.parse(payload.getStringOr(NetworkMessages.KEY_TEST_STYLE, ""), null);
    this.classicView =
        ClassicView.parse(
            payload.getStringOr(NetworkMessages.KEY_CLASSIC_VIEW, ""), ClassicView.COMPACT);
    this.dateFormat =
        DateFormat.parse(
            payload.getStringOr(NetworkMessages.KEY_DATE_FORMAT, ""), DateFormat.DAY_FIRST);
    ListTag trackList = payload.getListOrEmpty(NetworkMessages.KEY_TRACKS);
    for (int index = 0; index < trackList.size(); index++) {
      this.tracks.add(new Track(trackList.getCompoundOrEmpty(index), this.receivedAt, registries));
    }
    ListTag olderList = payload.getListOrEmpty(NetworkMessages.KEY_OLDER);
    for (int index = 0; index < olderList.size(); index++) {
      this.olderRewards.add(new OlderReward(olderList.getCompoundOrEmpty(index), registries));
    }
  }

  public static ClientRewardData parse(CompoundTag payload) {
    return parse(payload, registries());
  }

  public static ClientRewardData parse(CompoundTag payload, HolderLookup.Provider registries) {
    return new ClientRewardData(payload, registries);
  }

  static HolderLookup.Provider registries() {
    ClientPacketListener connection = Minecraft.getInstance().getConnection();
    return connection == null ? RegistryAccess.EMPTY : connection.registryAccess();
  }

  static ItemStack parseItemStack(CompoundTag tag) {
    return NetworkMessages.parseItemStack(tag, registries());
  }

  public static Component parseComponent(String json) {
    return parseComponent(json, registries());
  }

  static List<Component> parseLines(ListTag lines) {
    return parseLines(lines, registries());
  }

  private static Component parseComponent(String json, HolderLookup.Provider registries) {
    if (json == null || json.isEmpty()) {
      return Component.empty();
    }

    try {
      return NetworkMessages.componentFromJson(json, registries);
    } catch (RuntimeException exception) {
      return Component.literal(json);
    }
  }

  private static List<Component> parseLines(ListTag lines, HolderLookup.Provider registries) {
    List<Component> result = new ArrayList<>();
    for (int index = 0; index < lines.size(); index++) {
      result.add(parseComponent(lines.getStringOr(index, ""), registries));
    }
    return result;
  }

  public List<Track> getTracks() {
    return this.tracks;
  }

  public Track getTrack(String id) {
    for (Track track : this.tracks) {
      if (track.id().equals(id)) {
        return track;
      }
    }
    return null;
  }

  public List<OlderReward> getOlderRewardsShownOn(String trackId) {
    return this.olderRewards.stream()
        .filter(
            olderReward ->
                olderReward.track().equals(trackId) || this.getTrack(olderReward.track()) == null)
        .toList();
  }

  public String getSelectedTrack() {
    return this.selectedTrack;
  }

  public boolean isAllowSwitch() {
    return this.allowSwitch && this.forcedStyle == null;
  }

  public ScreenStyle getForcedStyle() {
    return this.forcedStyle;
  }

  public ScreenStyle getTestStyle() {
    return this.testStyle;
  }

  public ClassicView getClassicView() {
    return this.classicView;
  }

  public DateFormat getDateFormat() {
    return this.dateFormat;
  }

  public int countClaimable() {
    int count = this.olderRewards.size();
    for (Track track : this.tracks) {
      count += track.countClaimable();
    }
    return count;
  }

  public record Track(
      String id,
      Component title,
      ItemStack icon,
      TrackType type,
      ScreenStyle style,
      String banner,
      String theme,
      boolean shuffleDoors,
      MissedDayPolicy missedDays,
      int progress,
      int length,
      int streak,
      int bestStreak,
      int totalDays,
      int cycles,
      int todayIndex,
      int year,
      int month,
      int dayOfMonth,
      long secondsNext,
      long receivedAt,
      String eventStart,
      String eventEnd,
      List<Day> days) {

    Track(CompoundTag tag, long receivedAt, HolderLookup.Provider registries) {
      this(
          tag.getStringOr("Id", ""),
          parseComponent(tag.getStringOr("Title", ""), registries),
          NetworkMessages.parseItemStack(tag.getCompoundOrEmpty("Icon"), registries),
          TrackType.parse(tag.getStringOr("Type", ""), TrackType.MONTHLY),
          ScreenStyle.parse(tag.getStringOr("Style", ""), ScreenStyle.CALENDAR),
          tag.getStringOr("Banner", ""),
          tag.getStringOr("Theme", ""),
          tag.getBooleanOr("ShuffleDoors", false),
          MissedDayPolicy.parse(tag.getStringOr("Missed", ""), MissedDayPolicy.KEEP),
          tag.getIntOr("Progress", 0),
          tag.getIntOr("Length", 0),
          tag.getIntOr("Streak", 0),
          tag.getIntOr("Best", 0),
          tag.getIntOr("Total", 0),
          tag.getIntOr("Cycles", 0),
          tag.getIntOr("Today", 0),
          tag.getIntOr("Year", 0),
          tag.getIntOr("Month", 0),
          tag.getIntOr("DayOfMonth", 0),
          tag.getLongOr("SecondsNext", 0L),
          receivedAt,
          tag.getStringOr("EventStart", ""),
          tag.getStringOr("EventEnd", ""),
          parseDays(tag.getListOrEmpty("Days"), registries));
    }

    private static List<Day> parseDays(ListTag dayList, HolderLookup.Provider registries) {
      List<Day> days = new ArrayList<>();
      for (int index = 0; index < dayList.size(); index++) {
        days.add(new Day(index, dayList.getCompoundOrEmpty(index), registries));
      }
      return List.copyOf(days);
    }

    public int countClaimable() {
      int count = 0;
      for (Day day : this.days) {
        if (day.state() == DayState.CLAIMABLE) {
          count++;
        }
        if (day.milestoneReady()) {
          count++;
        }
      }
      return count;
    }

    public long getRemainingSeconds() {
      if (this.secondsNext < 0) {
        return -1;
      }

      long elapsed = (System.currentTimeMillis() - this.receivedAt) / 1000L;
      return Math.max(0, this.secondsNext - elapsed);
    }

    public int getTodayDayIndex() {
      for (Day day : this.days) {
        if (day.state() == DayState.TODAY) {
          return day.index();
        }
      }
      return -1;
    }

    public boolean isEventOver() {
      return this.type == TrackType.EVENT && this.eventEnd.isEmpty();
    }

    public int getCurrentDayIndex() {
      int todayDayIndex = this.getTodayDayIndex();
      if (todayDayIndex >= 0) {
        return todayDayIndex;
      }

      if (this.missedDays == MissedDayPolicy.CALENDAR && this.todayIndex >= 0) {
        return this.todayIndex;
      }

      return this.progress - 1;
    }

    public int getNextDayIndex() {
      int todayDayIndex = this.getTodayDayIndex();
      return todayDayIndex >= 0 ? todayDayIndex : this.getCurrentDayIndex() + 1;
    }

    public int getDaysUntil(int dayIndex) {
      return Math.max(1, dayIndex - this.getCurrentDayIndex());
    }
  }

  public record Day(
      int index,
      DayState state,
      ItemStack item,
      List<Component> lines,
      RewardRarity rarity,
      int milestone,
      boolean milestoneReady,
      boolean special,
      boolean rewardWithheld) {

    Day(int index, CompoundTag tag, HolderLookup.Provider registries) {
      this(
          index,
          DayState.parse(tag.getStringOr("State", "")),
          tag.contains("Item")
              ? NetworkMessages.parseItemStack(tag.getCompoundOrEmpty("Item"), registries)
              : ItemStack.EMPTY,
          parseLines(tag.getListOrEmpty("Lines"), registries),
          RewardRarity.parse(tag.getStringOr("Rarity", "")),
          tag.getIntOr("Milestone", 0),
          tag.getBooleanOr("MilestoneReady", false),
          tag.getBooleanOr("Special", false),
          !tag.contains("Item"));
    }

    public boolean hasMilestone() {
      return this.milestone > 0;
    }

    public boolean isSpecial() {
      return this.special || this.rarity.compareTo(RewardRarity.RARE) >= 0;
    }

    public boolean isRewardHidden() {
      return this.rewardWithheld
          && this.state != DayState.SKIP
          && this.state != DayState.EMPTY;
    }
  }

  public record OlderReward(
      String track, String period, int day, ItemStack item, List<Component> lines) {
    OlderReward(CompoundTag tag, HolderLookup.Provider registries) {
      this(
          tag.getStringOr("Track", ""),
          tag.getStringOr("Period", ""),
          tag.getIntOr("Day", 0),
          NetworkMessages.parseItemStack(tag.getCompoundOrEmpty("Item"), registries),
          parseLines(tag.getListOrEmpty("Lines"), registries));
    }
  }
}
