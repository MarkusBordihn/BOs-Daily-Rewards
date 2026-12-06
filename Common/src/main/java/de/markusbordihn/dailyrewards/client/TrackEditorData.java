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

import de.markusbordihn.dailyrewards.data.LenientEnums;
import de.markusbordihn.dailyrewards.data.rewards.RewardRarity;
import de.markusbordihn.dailyrewards.data.rewards.RewardType;
import de.markusbordihn.dailyrewards.data.track.TrackType;
import de.markusbordihn.dailyrewards.network.NetworkMessages;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public record TrackEditorData(
    String trackId,
    int month,
    int page,
    int pages,
    int dayCount,
    int firstDay,
    TrackType type,
    boolean shuffle,
    boolean enforced,
    String source,
    String revision,
    List<TrackInfo> tracks,
    List<EditorDay> days) {

  public static TrackEditorData parse(CompoundTag payload) {
    List<TrackInfo> tracks = new ArrayList<>();
    ListTag trackList = payload.getListOrEmpty(NetworkMessages.KEY_TRACKS);
    for (int index = 0; index < trackList.size(); index++) {
      tracks.add(TrackInfo.parse(trackList.getCompoundOrEmpty(index)));
    }
    int firstDay = payload.getIntOr("FirstDay", 0);
    List<EditorDay> days = new ArrayList<>();
    ListTag dayList = payload.getListOrEmpty("Days");
    for (int index = 0; index < dayList.size(); index++) {
      days.add(EditorDay.parse(firstDay + index, dayList.getCompoundOrEmpty(index)));
    }
    return new TrackEditorData(
        payload.getStringOr(NetworkMessages.KEY_TRACK, ""),
        payload.getIntOr("Month", 0),
        payload.getIntOr("Page", 0),
        Math.max(1, payload.getIntOr("Pages", 0)),
        payload.getIntOr("DayCount", 0),
        firstDay,
        TrackType.parse(payload.getStringOr("Type", ""), TrackType.MONTHLY),
        payload.getBooleanOr("Shuffle", false),
        payload.getBooleanOr("Enforced", false),
        payload.getStringOr("Source", ""),
        payload.getStringOr("Revision", ""),
        List.copyOf(tracks),
        List.copyOf(days));
  }

  public TrackInfo selectedTrack() {
    for (TrackInfo track : this.tracks) {
      if (track.id().equals(this.trackId)) {
        return track;
      }
    }
    return null;
  }

  public EditorDay day(int dayIndex) {
    int localIndex = dayIndex - this.firstDay;
    return localIndex >= 0 && localIndex < this.days.size() ? this.days.get(localIndex) : null;
  }

  public record TrackInfo(
      String id, Component title, ItemStack icon, boolean enabled, boolean enforced, TrackType type) {

    static TrackInfo parse(CompoundTag tag) {
      return new TrackInfo(
          tag.getStringOr("Id", ""),
          ClientRewardData.parseComponent(tag.getStringOr("Title", "")),
          ClientRewardData.parseItemStack(tag.getCompoundOrEmpty("Icon")),
          tag.getBooleanOr("Enabled", false),
          tag.getBooleanOr("Enforced", false),
          TrackType.parse(tag.getStringOr("Type", ""), TrackType.MONTHLY));
    }
  }

  public record EditorDay(int index, Source source, List<EditorEntry> entries) {

    static EditorDay parse(int index, CompoundTag tag) {
      List<EditorEntry> entries = new ArrayList<>();
      ListTag entryList = tag.getListOrEmpty("Entries");
      for (int entryIndex = 0; entryIndex < entryList.size(); entryIndex++) {
        entries.add(EditorEntry.parse(entryList.getCompoundOrEmpty(entryIndex)));
      }
      return new EditorDay(
          index, Source.parse(tag.getStringOr("Source", "")), List.copyOf(entries));
    }

    public boolean isEditable() {
      return this.source == Source.SET || this.source == Source.REPEAT;
    }
  }

  public record EditorEntry(
      ItemStack item,
      RewardType type,
      int count,
      RewardRarity rarity,
      List<Component> lines) {

    static EditorEntry parse(CompoundTag tag) {
      return new EditorEntry(
          ClientRewardData.parseItemStack(tag.getCompoundOrEmpty("Item")),
          RewardType.parse(tag.getStringOr("Type", "")),
          tag.getIntOr("Count", 0),
          RewardRarity.parse(tag.getStringOr("Rarity", "")),
          ClientRewardData.parseLines(tag.getListOrEmpty("Lines")));
    }
  }

  public enum Source {
    SET,
    REPEAT,
    FILL,
    EMPTY;

    private final String serializedName = this.name().toLowerCase(Locale.ROOT);

    static Source parse(String value) {
      return LenientEnums.parseUntrimmed(Source.class, value, EMPTY);
    }

    public String id() {
      return this.serializedName;
    }
  }
}
