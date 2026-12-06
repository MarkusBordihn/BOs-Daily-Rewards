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
import net.minecraft.nbt.Tag;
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
    ListTag trackList = payload.getList(NetworkMessages.KEY_TRACKS, Tag.TAG_COMPOUND);
    for (int index = 0; index < trackList.size(); index++) {
      tracks.add(TrackInfo.parse(trackList.getCompound(index)));
    }
    int firstDay = payload.getInt("FirstDay");
    List<EditorDay> days = new ArrayList<>();
    ListTag dayList = payload.getList("Days", Tag.TAG_COMPOUND);
    for (int index = 0; index < dayList.size(); index++) {
      days.add(EditorDay.parse(firstDay + index, dayList.getCompound(index)));
    }
    return new TrackEditorData(
        payload.getString(NetworkMessages.KEY_TRACK),
        payload.getInt("Month"),
        payload.getInt("Page"),
        Math.max(1, payload.getInt("Pages")),
        payload.getInt("DayCount"),
        firstDay,
        TrackType.parse(payload.getString("Type"), TrackType.MONTHLY),
        payload.getBoolean("Shuffle"),
        payload.getBoolean("Enforced"),
        payload.getString("Source"),
        payload.getString("Revision"),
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
          tag.getString("Id"),
          ClientRewardData.parseComponent(tag.getString("Title")),
          ClientRewardData.parseItemStack(tag.getCompound("Icon")),
          tag.getBoolean("Enabled"),
          tag.getBoolean("Enforced"),
          TrackType.parse(tag.getString("Type"), TrackType.MONTHLY));
    }
  }

  public record EditorDay(int index, Source source, List<EditorEntry> entries) {

    static EditorDay parse(int index, CompoundTag tag) {
      List<EditorEntry> entries = new ArrayList<>();
      ListTag entryList = tag.getList("Entries", Tag.TAG_COMPOUND);
      for (int entryIndex = 0; entryIndex < entryList.size(); entryIndex++) {
        entries.add(EditorEntry.parse(entryList.getCompound(entryIndex)));
      }
      return new EditorDay(index, Source.parse(tag.getString("Source")), List.copyOf(entries));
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
          ClientRewardData.parseItemStack(tag.getCompound("Item")),
          RewardType.parse(tag.getString("Type")),
          tag.getInt("Count"),
          RewardRarity.parse(tag.getString("Rarity")),
          ClientRewardData.parseLines(tag.getList("Lines", Tag.TAG_STRING)));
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
