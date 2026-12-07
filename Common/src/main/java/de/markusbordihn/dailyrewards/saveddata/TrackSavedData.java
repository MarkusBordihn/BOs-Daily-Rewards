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

package de.markusbordihn.dailyrewards.saveddata;

import de.markusbordihn.dailyrewards.Constants;
import de.markusbordihn.dailyrewards.data.track.DisabledPeriod;
import de.markusbordihn.dailyrewards.data.track.StoredTrack;
import de.markusbordihn.dailyrewards.data.track.TrackStore;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.LevelResource;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class TrackSavedData extends SavedData {

  public static final String FILE_ID = Constants.MOD_ID + "_tracks";
  private static final Logger log = LogManager.getLogger(Constants.LOG_NAME);
  public static final SavedDataType<TrackSavedData> TYPE =
      new SavedDataType<>(
          Identifier.fromNamespaceAndPath(Constants.MOD_ID, "tracks"),
          TrackSavedData::new,
          CompoundTag.CODEC.xmap(TrackSavedData::load, data -> data.save(new CompoundTag())),
          DataFixTypes.SAVED_DATA_STRUCTURE_FEATURE_INDICES);

  private TrackStore store;

  public TrackSavedData() {
    this(TrackStore.EMPTY);
  }

  private TrackSavedData(TrackStore store) {
    this.store = store;
  }

  public static TrackSavedData get(MinecraftServer server) {
    return LegacySavedDataFile.computeIfAbsent(
        server.getDataStorage(), server.getWorldPath(LevelResource.DATA), TYPE, FILE_ID);
  }

  public static TrackSavedData load(CompoundTag compoundTag) {
    TrackSavedData data =
        new TrackSavedData(
            TrackStore.codec(ItemStorage.codecFor(compoundTag))
                .parse(NbtOps.INSTANCE, compoundTag)
                .resultOrPartial(error -> log.error("{}: {}", FILE_ID, error))
                .orElse(TrackStore.EMPTY));
    if (ItemStorage.needsUpgrade(compoundTag)) {
      data.setDirty();
    }
    return data;
  }

  public CompoundTag save(CompoundTag compoundTag) {
    TrackStore.codec(ItemStorage.currentCodec())
        .encodeStart(NbtOps.INSTANCE, this.store)
        .resultOrPartial(error -> log.error("Unable to save {}: {}", FILE_ID, error))
        .ifPresent(tag -> compoundTag.merge((CompoundTag) tag));
    ItemStorage.writeVersions(compoundTag);
    return compoundTag;
  }

  public Map<String, StoredTrack> tracks() {
    return this.store.tracks();
  }

  public void put(String trackId, StoredTrack track) {
    this.update(store -> store.withTrack(trackId, track));
  }

  public List<DisabledPeriod> disabledPeriods(String trackId) {
    return this.store.disabledPeriods().getOrDefault(trackId, List.of());
  }

  public void putDisabledPeriods(String trackId, List<DisabledPeriod> periods) {
    this.update(store -> store.withDisabledPeriods(trackId, periods));
  }

  public boolean remove(String trackId) {
    if (!this.store.tracks().containsKey(trackId)) {
      return false;
    }

    this.update(store -> store.withoutTrack(trackId));
    return true;
  }

  private void update(UnaryOperator<TrackStore> operator) {
    TrackStore updated = operator.apply(this.store);
    if (updated.equals(this.store)) {
      return;
    }

    this.store = updated;
    this.setDirty();
  }
}
