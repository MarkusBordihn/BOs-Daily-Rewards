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

package de.markusbordihn.dailyrewards.data.player;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.markusbordihn.dailyrewards.core.storage.LenientCodecs;
import de.markusbordihn.dailyrewards.data.rewards.StoredItem;
import de.markusbordihn.dailyrewards.data.track.TrackState;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

public record PlayerProfile(
    String name,
    String onlineDate,
    int onlineSeconds,
    String remindedDate,
    String firstJoinDate,
    Map<String, TrackState> tracks) {

  public static final PlayerProfile EMPTY = new PlayerProfile("", "", 0, "", "", Map.of());

  public PlayerProfile {
    name = name == null ? "" : name;
    onlineDate = onlineDate == null ? "" : onlineDate;
    onlineSeconds = Math.max(0, onlineSeconds);
    remindedDate = remindedDate == null ? "" : remindedDate;
    firstJoinDate = firstJoinDate == null ? "" : firstJoinDate;
    tracks =
        tracks == null ? Map.of() : Collections.unmodifiableMap(new TreeMap<>(tracks));
  }

  public static Codec<PlayerProfile> codec(Codec<StoredItem> itemCodec) {
    return RecordCodecBuilder.create(
        instance ->
            instance
                .group(
                    Codec.STRING.optionalFieldOf("Name", "").forGetter(PlayerProfile::name),
                    Codec.STRING
                        .optionalFieldOf("OnlineDate", "")
                        .forGetter(PlayerProfile::onlineDate),
                    Codec.INT
                        .optionalFieldOf("OnlineSeconds", 0)
                        .forGetter(PlayerProfile::onlineSeconds),
                    Codec.STRING
                        .optionalFieldOf("RemindedDate", "")
                        .forGetter(PlayerProfile::remindedDate),
                    Codec.STRING
                        .optionalFieldOf("FirstJoinDate", "")
                        .forGetter(PlayerProfile::firstJoinDate),
                    LenientCodecs.map(Codec.STRING, TrackState.codec(itemCodec))
                        .optionalFieldOf("Tracks", Map.of())
                        .forGetter(PlayerProfile::tracks))
                .apply(instance, PlayerProfile::new));
  }

  public TrackState trackState(String trackId) {
    return this.tracks.getOrDefault(trackId, TrackState.EMPTY);
  }

  public PlayerProfile withTrack(String trackId, TrackState state) {
    if (state.equals(this.trackState(trackId))) {
      return this;
    }

    Map<String, TrackState> updatedTracks = new TreeMap<>(this.tracks);
    updatedTracks.put(trackId, state);
    return this.withTracks(updatedTracks);
  }

  public PlayerProfile withoutTrack(String trackId) {
    if (!this.tracks.containsKey(trackId)) {
      return this;
    }

    Map<String, TrackState> updatedTracks = new TreeMap<>(this.tracks);
    updatedTracks.remove(trackId);
    return this.withTracks(updatedTracks);
  }

  public PlayerProfile withName(String name) {
    return new PlayerProfile(
        name,
        this.onlineDate,
        this.onlineSeconds,
        this.remindedDate,
        this.firstJoinDate,
        this.tracks);
  }

  public PlayerProfile withOnlineDate(String onlineDate) {
    return new PlayerProfile(
        this.name,
        onlineDate,
        this.onlineSeconds,
        this.remindedDate,
        this.firstJoinDate,
        this.tracks);
  }

  public PlayerProfile withOnlineSeconds(int onlineSeconds) {
    return new PlayerProfile(
        this.name,
        this.onlineDate,
        onlineSeconds,
        this.remindedDate,
        this.firstJoinDate,
        this.tracks);
  }

  public PlayerProfile withRemindedDate(String remindedDate) {
    return new PlayerProfile(
        this.name,
        this.onlineDate,
        this.onlineSeconds,
        remindedDate,
        this.firstJoinDate,
        this.tracks);
  }

  public PlayerProfile withFirstJoinDate(String firstJoinDate) {
    return new PlayerProfile(
        this.name,
        this.onlineDate,
        this.onlineSeconds,
        this.remindedDate,
        firstJoinDate,
        this.tracks);
  }

  public PlayerProfile withTracks(Map<String, TrackState> tracks) {
    return new PlayerProfile(
        this.name,
        this.onlineDate,
        this.onlineSeconds,
        this.remindedDate,
        this.firstJoinDate,
        tracks);
  }
}
