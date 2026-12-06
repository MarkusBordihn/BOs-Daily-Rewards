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
import net.minecraft.nbt.Tag;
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
    this.selectedTrack = payload.getString(NetworkMessages.KEY_TRACK);
    this.allowSwitch = payload.getBoolean(NetworkMessages.KEY_ALLOW_SWITCH);
    this.forcedStyle = ScreenStyle.parse(payload.getString(NetworkMessages.KEY_FORCED_STYLE), null);
    this.testStyle = ScreenStyle.parse(payload.getString(NetworkMessages.KEY_TEST_STYLE), null);
    this.classicView =
        ClassicView.parse(payload.getString(NetworkMessages.KEY_CLASSIC_VIEW), ClassicView.COMPACT);
    ListTag trackList = payload.getList(NetworkMessages.KEY_TRACKS, Tag.TAG_COMPOUND);
    for (int index = 0; index < trackList.size(); index++) {
      this.tracks.add(new Track(trackList.getCompound(index), this.receivedAt));
    }
    ListTag olderList = payload.getList(NetworkMessages.KEY_OLDER, Tag.TAG_COMPOUND);
    for (int index = 0; index < olderList.size(); index++) {
      this.olderRewards.add(new OlderReward(olderList.getCompound(index)));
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
    return ItemStack.parseOptional(registries(), tag);
  }

  public static Component parseComponent(String json) {
    if (json == null || json.isEmpty()) {
      return Component.empty();
    }

    try {
      Component component = Component.Serializer.fromJson(json, registries());
      return component == null ? Component.empty() : component;
    } catch (RuntimeException exception) {
      return Component.literal(json);
    }
  }

  static List<Component> parseLines(ListTag lines) {
    List<Component> result = new ArrayList<>();
    for (int index = 0; index < lines.size(); index++) {
      result.add(parseComponent(lines.getString(index)));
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
          tag.getString("Id"),
          parseComponent(tag.getString("Title")),
          parseItemStack(tag.getCompound("Icon")),
          TrackType.parse(tag.getString("Type"), TrackType.MONTHLY),
          ScreenStyle.parse(tag.getString("Style"), ScreenStyle.CALENDAR),
          tag.getString("Banner"),
          MissedDayPolicy.parse(tag.getString("Missed"), MissedDayPolicy.KEEP),
          tag.getInt("Progress"),
          tag.getInt("Length"),
          tag.getInt("Streak"),
          tag.getInt("Best"),
          tag.getInt("Total"),
          tag.getInt("Cycles"),
          tag.getInt("Today"),
          tag.getInt("Year"),
          tag.getInt("Month"),
          tag.getInt("DayOfMonth"),
          tag.getLong("SecondsNext"),
          receivedAt,
          tag.getString("EventStart"),
          tag.getString("EventEnd"),
          parseDays(tag.getList("Days", Tag.TAG_COMPOUND)));
    }

    private static List<Day> parseDays(ListTag dayList) {
      List<Day> days = new ArrayList<>();
      for (int index = 0; index < dayList.size(); index++) {
        days.add(new Day(index, dayList.getCompound(index)));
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
          DayState.parse(tag.getString("State")),
          tag.contains("Item") ? parseItemStack(tag.getCompound("Item")) : ItemStack.EMPTY,
          parseLines(tag.getList("Lines", Tag.TAG_STRING)),
          RewardRarity.parse(tag.getString("Rarity")),
          tag.getInt("Milestone"),
          tag.getBoolean("Special"),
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
          tag.getString("Track"),
          tag.getString("Period"),
          tag.getInt("Day"),
          parseItemStack(tag.getCompound("Item")),
          parseLines(tag.getList("Lines", Tag.TAG_STRING)));
    }
  }
}
