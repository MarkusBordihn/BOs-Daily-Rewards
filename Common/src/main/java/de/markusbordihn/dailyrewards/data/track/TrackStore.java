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
import de.markusbordihn.dailyrewards.data.rewards.StoredItem;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public record TrackStore(
    Map<String, StoredTrack> tracks, Map<String, List<DisabledPeriod>> disabledPeriods) {

  public static final TrackStore EMPTY = new TrackStore(Map.of(), Map.of());

  public TrackStore {
    tracks = tracks == null ? Map.of() : Collections.unmodifiableMap(new TreeMap<>(tracks));
    disabledPeriods =
        disabledPeriods == null
            ? Map.of()
            : Collections.unmodifiableMap(new TreeMap<>(disabledPeriods));
  }

  public static Codec<TrackStore> codec(Codec<StoredItem> itemCodec) {
    return RecordCodecBuilder.create(
        instance ->
            instance
                .group(
                    LenientCodecs.map(Codec.STRING, StoredTrack.codec(itemCodec))
                        .optionalFieldOf("Tracks", Map.of())
                        .forGetter(TrackStore::tracks),
                    LenientCodecs.map(Codec.STRING, LenientCodecs.list(DisabledPeriod.CODEC))
                        .optionalFieldOf("DisabledPeriods", Map.of())
                        .forGetter(TrackStore::disabledPeriods))
                .apply(instance, TrackStore::new));
  }

  public TrackStore withTrack(String trackId, StoredTrack track) {
    Map<String, StoredTrack> updatedTracks = new TreeMap<>(this.tracks);
    updatedTracks.put(trackId, track);
    return new TrackStore(updatedTracks, this.disabledPeriods);
  }

  public TrackStore withDisabledPeriods(String trackId, List<DisabledPeriod> periods) {
    Map<String, List<DisabledPeriod>> updatedPeriods = new TreeMap<>(this.disabledPeriods);
    if (periods.isEmpty()) {
      updatedPeriods.remove(trackId);
    } else {
      updatedPeriods.put(trackId, List.copyOf(periods));
    }
    return new TrackStore(this.tracks, updatedPeriods);
  }

  public TrackStore withoutTrack(String trackId) {
    Map<String, StoredTrack> updatedTracks = new TreeMap<>(this.tracks);
    updatedTracks.remove(trackId);
    Map<String, List<DisabledPeriod>> updatedPeriods = new TreeMap<>(this.disabledPeriods);
    updatedPeriods.remove(trackId);
    return new TrackStore(updatedTracks, updatedPeriods);
  }
}
