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
  private final long receivedAt;

  private ClientRewardData(CompoundTag payload) {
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
    ListTag trackList = payload.getListOrEmpty(NetworkMessages.KEY_TRACKS);
    for (int index = 0; index < trackList.size(); index++) {
      this.tracks.add(new Track(trackList.getCompoundOrEmpty(index), this.receivedAt));
    }
    ListTag olderList = payload.getListOrEmpty(NetworkMessages.KEY_OLDER);
    for (int index = 0; index < olderList.size(); index++) {
      this.olderRewards.add(new OlderReward(olderList.getCompoundOrEmpty(index)));
    }
  }

  public static ClientRewardData parse(CompoundTag payload) {
    return new ClientRewardData(payload);
  }

  static HolderLookup.Provider registries() {
    ClientPacketListener connection = Minecraft.getInstance().getConnection();
    return connection == null ? RegistryAccess.EMPTY : connection.registryAccess();
  }

  static ItemStack parseItemStack(CompoundTag tag) {
    return NetworkMessages.parseItemStack(tag, registries());
  }

  public static Component parseComponent(String json) {
    if (json == null || json.isEmpty()) {
      return Component.empty();
    }

    try {
      return NetworkMessages.componentFromJson(json, registries());
    } catch (RuntimeException exception) {
      return Component.literal(json);
    }
  }

  static List<Component> parseLines(ListTag lines) {
    List<Component> result = new ArrayList<>();
    for (int index = 0; index < lines.size(); index++) {
      result.add(parseComponent(lines.getStringOr(index, "")));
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

  public List<OlderReward> getOlderRewards() {
    return this.olderRewards;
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

    Track(CompoundTag tag, long receivedAt) {
      this(
          tag.getStringOr("Id", ""),
          parseComponent(tag.getStringOr("Title", "")),
          parseItemStack(tag.getCompoundOrEmpty("Icon")),
          TrackType.parse(tag.getStringOr("Type", ""), TrackType.MONTHLY),
          ScreenStyle.parse(tag.getStringOr("Style", ""), ScreenStyle.CALENDAR),
          tag.getStringOr("Banner", ""),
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
          parseDays(tag.getListOrEmpty("Days")));
    }

    private static List<Day> parseDays(ListTag dayList) {
      List<Day> days = new ArrayList<>();
      for (int index = 0; index < dayList.size(); index++) {
        days.add(new Day(index, dayList.getCompoundOrEmpty(index)));
      }
      return List.copyOf(days);
    }

    public int countClaimable() {
      int count = 0;
      for (Day day : this.days) {
        if (day.state() == DayState.CLAIMABLE) {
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
  }

  public record Day(
      int index,
      DayState state,
      ItemStack item,
      List<Component> lines,
      RewardRarity rarity,
      int milestone,
      boolean special,
      boolean rewardWithheld) {

    Day(int index, CompoundTag tag) {
      this(
          index,
          DayState.parse(tag.getStringOr("State", "")),
          tag.contains("Item") ? parseItemStack(tag.getCompoundOrEmpty("Item")) : ItemStack.EMPTY,
          parseLines(tag.getListOrEmpty("Lines")),
          RewardRarity.parse(tag.getStringOr("Rarity", "")),
          tag.getIntOr("Milestone", 0),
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
          && this.state != DayState.LOCKED
          && this.state != DayState.EMPTY;
    }
  }

  public record OlderReward(
      String track, String period, int day, ItemStack item, List<Component> lines) {
    OlderReward(CompoundTag tag) {
      this(
          tag.getStringOr("Track", ""),
          tag.getStringOr("Period", ""),
          tag.getIntOr("Day", 0),
          parseItemStack(tag.getCompoundOrEmpty("Item")),
          parseLines(tag.getListOrEmpty("Lines")));
    }
  }
}
